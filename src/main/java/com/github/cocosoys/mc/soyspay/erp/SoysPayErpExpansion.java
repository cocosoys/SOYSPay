package com.github.cocosoys.mc.soyspay.erp;

import com.github.cocosoys.mc.mcerp.ErpMenus;
import com.github.cocosoys.mc.mcerp.McerpExpansion;
import com.github.cocosoys.mc.soyshttpovermc.api.SoysHttpOverMcApi;
import com.github.cocosoys.mc.soyshttpovermc.web.WebRegistry;
import com.github.cocosoys.mc.soyspay.i18n.SoysPayI18n;
import com.github.cocosoys.mc.soyspay.spring.controller.SoysPayAdminController;
import com.github.cocosoys.mc.soyspay.spring.controller.SoysPayConfigController;
import com.github.cocosoys.mc.soyspay.spring.controller.SoysPayController;
import com.github.cocosoys.mc.soyspay.spring.support.SoysPayPerms;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * SOYSPay 的 MCERP 门户模块：<b>登记菜单 + 托管 ERP 前端独立命名空间</b>。
 *
 * <p>仅在服务器装有 MCERP 时实例化（{@code SOYSPay#onEnable()} 内先判定
 * {@code isPluginEnabled("MCERP")}），否则本类不会被加载，SOYSPay 的收银端点与
 * 客户页面仍可独立运行——这是"双扩展"（web 扩展 + ERP 门户）得以成立的前提。</p>
 *
 * <p><b>D2：页面隔离，API 不迁移</b></p>
 * <ul>
 *   <li><b>API 保持在 {@code /api/plugins/SOYSPay}</b>：端点全部由
 *       {@link com.github.cocosoys.mc.soyspay.SoysPayExpansion#buildControllers()}
 *       注册，前缀取 owner 插件名（plugin.yml 的 name），与 identifier 无关。
 *       因此本扩展<b>不提供任何 controller 实例</b>，避免路由重复登记；</li>
 *   <li><b>ERP 前端独立在 {@code /web/plugins/SOYSPay-ERP}</b>：jar 内 {@code erp-dist/}
 *       经 {@code registerResourceDirectory(..., proxy=true)} 挂到该命名空间，
 *       与客户侧 {@code /web/plugins/SOYSPay}（商城入口 + pay.html 收银台）完全不交叉；</li>
 *   <li>按钮权限仍由 {@code ControllerPermScanner} 从三个 controller 类
 *       （收银 / ERP 管理 / 插件配置）的 {@code @ApiPermission} 反射投影，
 *       投影只需要类，不需要实例；漏传类会导致对应权限节点不出现在菜单树，
 *       非 OP 角色无法被授权（配置菜单的 load/save 会 403）。</li>
 * </ul>
 *
 * <p><b>为什么必须覆写 registerPages()</b>：父类按 {@code resourceRoot()} 自动补
 * {@code /web/plugins/<owner 插件名>} 前缀，只会挂到 {@code /web/plugins/SOYSPay}；
 * 且 indexRule / spaFallback 按 owner 名注册。这里改用 {@code proxy=true} 显式指定
 * basePath，并按 URL 第 3 段 {@code SOYSPay-ERP} 注册规则键
 * （{@code WebRegistry.ownerOf()} 取 {@code /web/plugins/<第 3 段>/...}）。</p>
 *
 * <p><b>契约注入说明</b>：{@code ContractInjector} 按 {@code Entry.ownerPlugin}
 * （真实插件名 SOYSPay）注入契约，所以 ERP 页拿到的 {@code apiFullPrefix} 仍是
 * {@code /api/plugins/SOYSPay}（正确，D2 要求不迁 API），{@code erpModuleRoot} 仍是
 * {@code /soyspayerp}；只有 {@code pageBase} 指向 {@code /web/plugins/SOYSPay/} 需要
 * 在前端构建期覆盖为 {@code /web/plugins/SOYSPay-ERP/}。</p>
 */
public final class SoysPayErpExpansion extends McerpExpansion {

    /** ERP 模块标识（遵循 {@code xxx-ERP} 命名约定，与 web 扩展的 {@code soyspay} 分离）。 */
    public static final String IDENTIFIER = "SOYSPay-ERP";

    /**
     * ERP 页面命名空间名 = URL 第 3 段（{@code /web/plugins/SOYSPay-ERP/...}）。
     *
     * <p>大小写敏感：{@code ApiRegistry}/{@code WebRegistry} 用插件名原样拼路径，
     * 写成小写会与真实注册的 URL 不匹配，indexRule / spaFallback 全部失效。</p>
     */
    public static final String ERP_NAMESPACE = "SOYSPay-ERP";

    /** jar 内 ERP 前端产物目录（与客户侧 {@code dist/} 分开放置）。 */
    private static final String ERP_RESOURCE_ROOT = "erp-dist";

    /** 菜单落地的静态页（erp-dist 内文件，非前端路由段）。 */
    private static final String LANDING_PAGE = "/index.html";

    /** 本扩展托管页面的 tag：与父类的 {@code expansion:<id>} 区分，便于精确注销。 */
    private static final String ERP_PAGES_TAG = "expansion:" + IDENTIFIER + ":pages";

    @Override
    public String getIdentifier() {
        return IDENTIFIER;
    }

    // ================================================================
    //  ERP 页面命名空间（D2 隔离核心）
    // ================================================================

    /**
     * ERP 页面根：{@code /web/plugins/SOYSPay-ERP}。
     *
     * <p>走 {@code ApiToolkitApi.pageFullPrefix(ERP_NAMESPACE)} 只是补 {@code /web/plugins/}
     * 前缀（该方法不会小写化、不会套 NameSafe），大小写与 {@code WebRegistry.resolvePath}
     * 一致；API 未就绪时回退硬编码常量。</p>
     */
    private String erpPageRoot() {
        SoysHttpOverMcApi api = getApi();
        if (api != null) {
            String prefix = api.getToolkit().pageFullPrefix(ERP_NAMESPACE);
            if (prefix != null && !prefix.isEmpty()) {
                return prefix;
            }
        }
        return "/web/plugins/" + ERP_NAMESPACE;
    }

    /** 页面 URL 前缀 = ERP 独立命名空间（菜单 componentFull 的根前缀）。 */
    @Override
    public String pageRoot() {
        return erpPageRoot();
    }

    /**
     * menu component 前缀与 {@link #pageRoot()} 同值：erp-dist 的 index.html 在目录根部，
     * 没有前端路由分组段，因此不能用会拼安全目录名的 {@code component()}。
     */
    @Override
    public String pageDirRoot() {
        return pageRoot();
    }

    /** ERP 前端产物目录（供覆写的 {@link #registerPages()} 使用）。 */
    @Override
    protected String resourceRoot() {
        return ERP_RESOURCE_ROOT;
    }

    /**
     * 把 {@code erp-dist} 托管到 {@code /web/plugins/SOYSPay-ERP}。
     *
     * <p>与父类 {@code registerPages()} 的两点差异：
     * <ol>
     *   <li>{@code proxy=true} + 显式 {@code basePath}：不补 owner 插件名前缀；</li>
     *   <li>indexRule / spaFallback 的键用 {@link #ERP_NAMESPACE}（URL 第 3 段），
     *       不能用 owner 插件名 {@code SOYSPay}——那属于客户页命名空间。</li>
     * </ol>
     * 磁盘目录 {@code plugins/SOYSPay/erp-dist} 优先（支持热替换），缺失时回退 jar 内资源。</p>
     */
    @Override
    protected boolean registerPages() {
        Plugin o = getOwner();
        SoysHttpOverMcApi a = getApi();
        if (o == null || a == null) {
            return false;
        }
        String root = resourceRoot();
        if (root == null || root.trim().isEmpty()) {
            return true;
        }
        try {
            Set<WebRegistry.Entry> es;
            File disk = new File(o.getDataFolder(), root.trim());
            if (disk.isDirectory()) {
                es = a.getWebPage().registerDirectory(o, erpPageRoot(), disk, true);
            } else {
                es = a.getWebPage().registerResourceDirectory(o, erpPageRoot(),
                        o.getClass().getClassLoader(), root.trim(), true);
            }
            if (es != null) {
                for (WebRegistry.Entry e : es) {
                    e.tags.add(ERP_PAGES_TAG);
                }
            }
            // 键 = /web/plugins/<第 3 段>/... 的第 3 段，见 WebRegistry.ownerOf()
            a.getWebPage().setIndexRule(ERP_NAMESPACE, true, "index");
            a.getWebPage().setSpaFallback(ERP_NAMESPACE, true);
            // 与父类 registerPages()（SOYSHTTPOverMC 1.5.2+）流程对齐：目录托管与 SPA 回退之后
            // 调用扩展声明页钩子。MCERP 1.5.2（ErpDeclaredPages / McErpHostExpansion）把 ERP 模块页
            // 归口各模块插件在自己的 registerDeclaredPages() 中申报，本类继承了父类空实现，当前不申报——
            // ERP 页面位于 /web/plugins/SOYSPay-ERP（proxy=true 自定义命名空间），不在 owner
            // （插件名 SOYSPay）的 /web/plugins/SOYSPay 命名空间内；框架
            // WebRegistry.declarePage() 对以 /web/plugins/ 开头且不落在本 owner 命名空间的 route
            // 按“越界命名空间”拒绝（返回 null + warn），因此 ERP 的 SPA 路由
            // /web/plugins/SOYSPay-ERP/soyspayerp/order 暂不能经 declarePage 申报。
            // 物理登记项（erp-dist 下的 index.html 等）不受影响，/soyshttp pages all 照常列出。
            registerDeclaredPages();
            return true;
        } catch (Exception ex) {
            Bukkit.getLogger().warning("[SOYSPay] ERP 页面托管失败（" + ERP_NAMESPACE + "）: " + ex.getMessage());
            return false;
        }
    }

    /**
     * 精确注销 ERP 页面与 ERP 命名空间规则。
     *
     * <p><b>刻意不调用 super</b>：父类会 {@code removeIndexRule(owner.getName())} /
     * {@code removeSpaFallback(owner.getName())}，而 {@code SOYSPay} 那两条规则属于
     * {@code SoysPayExpansion} 的客户页命名空间；本扩展先于主扩展注销，会把客户页的
     * 目录兜底与 SPA 回退一并清掉。</p>
     */
    @Override
    protected void unregisterPages() {
        SoysHttpOverMcApi a = getApi();
        if (a == null) {
            return;
        }
        try {
            a.getWebPage().unregisterByTag(ERP_PAGES_TAG);
            a.getWebPage().removeIndexRule(ERP_NAMESPACE);
            a.getWebPage().removeSpaFallback(ERP_NAMESPACE);
        } catch (Exception ex) {
            Bukkit.getLogger().warning("[SOYSPay] ERP 页面反注册失败: " + ex.getMessage());
        }
    }

    /** 端点全部由 {@code SoysPayExpansion} 注册，本扩展不提供 controller 实例。 */
    @Override
    protected List<Object> buildControllers() {
        return Collections.emptyList();
    }

    // ================================================================
    //  门户元信息
    // ================================================================

    @Override
    protected String displayName() {
        return SoysPayI18n.t("soyspay.menu.module", "收款管理");
    }

    @Override
    protected String icon() {
        return "wallet";
    }

    @Override
    protected int sortOrder() {
        return 90;
    }

    @Override
    protected String permission() {
        return SoysPayPerms.ORDER_LIST;
    }

    // ================================================================
    //  ERP 菜单
    // ================================================================

    /**
     * 只声明一个「收款订单」C 菜单，作为模块的<b>二级菜单</b>。
     *
     * <p>MCERP 的 {@code ErpMenuServiceImpl#buildMenuTree()} 会为每个已登记模块自动生成
     * 一级 M 目录（menuName = {@link #displayName()}「收款管理」，path = /&lt;id 小写&gt;），
     * {@code menus()} 返回的根节点直接挂到该目录下成为二级。若在此再包一层
     * {@code dir("soyspay", ...)}，就会形成「模块目录 → 收款管理 → 收款订单」三级结构。</p>
     *
     * <p>{@code componentFull("/index.html")} 经 {@link #pageRoot()} 拼出
     * {@code /web/plugins/SOYSPay-ERP/index.html}，即 ERP 独立命名空间的管理台入口；
     * 客户侧 {@code /web/plugins/SOYSPay/index.html} 是商城入口，两者互不引用。</p>
     *
 * <p>F 按钮仍由 {@code ControllerPermScanner} 从 {@link #menus()} 传入的三个
 * controller 类（含 {@code SoysPayConfigController}）的 {@code @ApiPermission}
 * 投影，与菜单层级无关。</p>
     */
    @Override
    protected ErpMenus menus() {
        return ErpMenus.create()
                .menu("order", SoysPayI18n.t("soyspay.menu.order", "收款订单"), "list",
                        SoysPayController.class, SoysPayAdminController.class,
                        SoysPayConfigController.class)
                .componentFull(LANDING_PAGE)
                .perms(SoysPayPerms.ORDER_LIST)
                .orderNum(90);
    }
}

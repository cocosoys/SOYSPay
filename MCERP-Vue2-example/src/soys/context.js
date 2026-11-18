/**
 * SOYS 平台契约消费封装（@soys 契约 v5 · 严格消费）。
 *
 * 契约文件 public/__SOYS_CONTEXT__.js 由 MCERP / SOYS ContractInjector 按 owner 插件注入后下发，
 * 子应用只是接收方：这里【只读取】window.SOYS_CONTEXT 的既有字段，
 * 不新增任何全局命名、不改写契约文件、不提供任何兜底值。
 * 契约缺失或字段残缺一律视为部署错误并直接抛错，避免静默落到错误的 API / 页面命名空间。
 *
 * 契约原语（SoysContextContractVO，SOYS v1.4.1+）：
 *   scheme / host / port / apiPrefix / pluginsPrefix / apiFullPrefix / pageFullPrefix
 *   / webResourcePrefix / pageBase / spaFallback / fpEnabled / fpStrict
 *
 * v5：
 *   - apiBaseURL 直接取 apiFullPrefix（移除 development 三元拆分 '/api' 兜底）；
 *   - pageBase 取契约 pageBase，history / hash 由契约 spaFallback 决定，不再写死 'history'；
 *   - moduleRoot 改取契约 erpModuleRoot（由 MCERP 的 McerpExpansion 注入），
 *     不再由 pluginsPrefix 末段（owner 插件名）反推——identifier ≠ 插件名时反推必然错位。
 *
 * D2（页面命名空间隔离）：
 *   ERP 管理台经 registerResourceDirectory(proxy=true) 挂在 /web/plugins/SOYSPay-ERP，
 *   但 ContractInjector 按 Entry.ownerPlugin（真实插件名 SOYSPay）注入契约，
 *   所以 pageBase 必然是 /web/plugins/SOYSPay/ ——那是「客户页」命名空间。
 *   构建期用 VUE_APP_SOYS_PAGE_BASE 只覆盖 vue-router 的 base；
 *   apiBaseURL / moduleRoot / pagePrefix 全部仍严格取契约，不做任何兜底改写：
 *     · apiBaseURL = /api/plugins/SOYSPay（D2 明确放弃 API 迁移）
 *     · pagePrefix = /web/plugins/SOYSPay（收银台 pay.html 仍挂在这里，下单页要拼它的链接）
 */
const ctx = typeof window !== 'undefined' ? window.SOYS_CONTEXT : null

if (!ctx) {
  throw new Error('[SOYS] 契约未注入：必须由托管层注入 __SOYS_CONTEXT__.js 后再加载本应用')
}

// 本应用运行所需的契约字段，缺一则视为契约版本不匹配 / 注入异常（不做静默兜底）
const REQUIRED_FIELDS = [
  'scheme', 'host', 'port', 'apiPrefix', 'pluginsPrefix', 'apiFullPrefix',
  'pageFullPrefix', 'pageBase', 'webResourcePrefix', 'spaFallback'
]
const missing = REQUIRED_FIELDS.filter(k => ctx[k] === undefined || ctx[k] === null || ctx[k] === '')
if (missing.length) {
  throw new Error('[SOYS] 契约字段缺失：' + missing.join(', '))
}

// owner 插件标识 = pluginsPrefix 的末段（/plugins/SOYSHTTPOverMC-ERP → SOYSHTTPOverMC-ERP）
const segments = ctx.pluginsPrefix.split('/').filter(Boolean)
const moduleId = segments[segments.length - 1]

// ERP 模块标识 / 模块路由根：由 MCERP 的 McerpExpansion 经契约注入。
// 二者与 owner 插件名解耦：identifier ≠ 插件名时（SOYSPay-ERP vs SOYSPay），
// 按插件名反推会得到 /soyspay，而后端模块路由是 /soyspayerp，侧边栏必然裁不出子树。
const erpModuleId = typeof ctx.erpModuleId === 'string' ? ctx.erpModuleId.trim() : ''
const erpModuleRoot = typeof ctx.erpModuleRoot === 'string' ? ctx.erpModuleRoot.trim() : ''
if (!erpModuleRoot) {
  throw new Error('[SOYS] 契约缺少 erpModuleRoot：本插件的 ERP 模块未登记（MCERP 未安装/未启用），'
    + '或 MCERP 版本未注入契约模块根。当前 pluginsPrefix=' + ctx.pluginsPrefix)
}
if (erpModuleRoot.charAt(0) !== '/') {
  throw new Error('[SOYS] 契约 erpModuleRoot 必须以 / 开头：' + erpModuleRoot)
}
// NameSafe.path 规则（仅字母 / 数字 / 下划线并转小写，对齐 MCERP NameSafe.path()，
// 也等于 MenuRouteServiceImpl 模块 path 的 /<safeName>）
const moduleRoot = erpModuleRoot
const moduleKey = moduleRoot.replace(/^\/+/, '').toLowerCase()
if (!moduleKey) {
  throw new Error('[SOYS] 契约 erpModuleRoot 无法派生模块路由名：' + erpModuleRoot)
}

const apiBaseURL = ctx.apiFullPrefix
const pagePrefix = ctx.pageFullPrefix

// 构建期页面命名空间覆盖（仅 vue-router base）。未设置时保持严格消费契约值。
// 以 / 结尾规范化，避免 vue-router 把 base 当成文件路径片段处理。
const erpPageBaseEnv = process.env.VUE_APP_SOYS_PAGE_BASE || ''
const pageBase = erpPageBaseEnv
  ? (erpPageBaseEnv.charAt(erpPageBaseEnv.length - 1) === '/' ? erpPageBaseEnv : erpPageBaseEnv + '/')
  : ctx.pageBase

const soysContext = {
  version: 5,
  server: ctx,                    // 服务器环境原语（只读）
  injected: true,
  apiPrefix: ctx.apiPrefix,
  pluginsPrefix: ctx.pluginsPrefix,
  pagePrefix,                     // 契约 pageFullPrefix
  pageBase,                       // vue-router base（D2：ERP 命名空间覆盖，见上方说明）
  apiBaseURL,                     // axios baseURL / 上传 action / 头像回显统一使用
  moduleId,                       // owner 插件名
  erpModuleId,                    // ERP 模块标识（契约注入，如 SOYSPay-ERP）
  moduleKey,                      // 模块路由名（erpModuleRoot 去首斜杠并小写）
  moduleRoot,                     // 模块路由根（= MCERP MenuRouteServiceImpl 的 /<safeName>）
  loginUrl: '/login.html',
  capabilities: {
    spaFallback: ctx.spaFallback  // true → history；false → hash
  },

  /** 识别服务器提供的完整后端地址（基于注入原语运行时组装） */
  resolveServer() {
    const origin = ctx.scheme + '://' + ctx.host + (ctx.port && ctx.port !== 80 ? ':' + ctx.port : '')
    return {
      origin,
      scheme: ctx.scheme,
      host: ctx.host,
      port: ctx.port,
      backendBase: origin + apiBaseURL,
      loginUrl: origin + soysContext.loginUrl
    }
  }
}

// 暴露到全局便于浏览器控制台核对注入结果：window.SOYS_CONTEXT_API（既有调试通道，不新增命名）
if (typeof window !== 'undefined') {
  window.SOYS_CONTEXT_API = soysContext
}

export default soysContext

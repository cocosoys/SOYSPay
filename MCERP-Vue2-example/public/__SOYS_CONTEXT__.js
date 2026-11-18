// SOYS ContractInjector 自动契约文件（@soys 契约 v4）
// 伺服时把占位符 __SOYS_CONTEXT__ 替换为服务器环境原语 JSON：
//   { "scheme":"http|https", "host":"...", "port":8080,
//     "apiPrefix":"/api", "pluginsPrefix":"/plugins",
//     "apiFullPrefix":"/api/plugins/SOYSHTTPOverMC-ERP",
//     "pageFullPrefix":"/web/plugins/SOYSHTTPOverMC-ERP",
//     "webResourcePrefix":"web/plugins/SOYSHTTPOverMC-ERP/page/" }
// （旧字段 fullPrefix / pagePrefix 已由 apiFullPrefix / pageFullPrefix 取代）
// 换服务器 / 改 api-prefix 后无需改动任何前端代码，重新请求即自动适配。
window.SOYS_CONTEXT = typeof __SOYS_CONTEXT__ !== 'undefined' ? __SOYS_CONTEXT__ : null;

// HTML 资源引用改写排除列表（前缀匹配）：
// /api 为 SOYS API 保留前缀（默认已排除）；/prod-api 为应用 API 前缀，必须显式声明，
// 避免 index.html 中的 API 请求被改写为插件资源路径。
//
// /common/*、/soys-auth.js 是主插件 SOYSHTTPOverMC 的「站点根」公共资源
// （core/src/main/resources/dist/common/...），不属于任何附属插件命名空间。
// 不排除时 ContractInjector.maybeRewriteHtml 会按 owner 插件名把它们改写成
// /web/plugins/SOYSPay/common/vue.min.js → 404，导致管理台白屏。
// 该列表按 owner 缓存，客户侧 dist 与 ERP 侧 erp-dist 使用同一份文件，行为一致。
window.SOYS_CONTEXT_EXCLUDES = ["/prod-api", "/api", "/common", "/soys-auth.js"];

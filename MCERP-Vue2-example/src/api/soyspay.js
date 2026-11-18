import request from '@/utils/request'

/**
 * SOYSPay 业务端点（契约 baseURL 已注入 = /api/plugins/SOYSPay，此处只写相对路径）。
 *
 * 端点契约（后端 SoysPayController / SoysPayNotifyController）：
 *   POST /order/create        操作员下单（需 soyspay.order.create 权限）
 *   GET  /order/{orderNo}     查询订单（@Anonymous，收银台轮询用）
 *   GET  /mock/pay/{orderNo}  模拟支付（@Anonymous，仅 Mock 渠道）
 *   GET  /channels            可用渠道清单（@Anonymous）
 *   POST /notify/{channel}    渠道异步回调（渠道服务端 → 后端，前端不调用）
 */

/** 创建收款订单：返回 PayOrderVo（含 orderNo / cashierUrl） */
export function createOrder(data) {
  return request({
    url: '/order/create',
    method: 'post',
    data
  })
}

/** 查询订单（收银台轮询 / 管理页详情复用） */
export function getOrder(orderNo) {
  return request({
    url: '/order/' + encodeURIComponent(orderNo),
    method: 'get'
  })
}

/** 可用支付渠道清单：返回 [{ channel, name, mock }]（mock 为 "true"/"false" 字符串） */
export function listChannels() {
  return request({
    url: '/channels',
    method: 'get'
  })
}

/* ==================================================================
 * ERP 管理面端点（SoysPayAdminController，全部 @ApiPermission 需登录态）
 * 注意：API 前缀仍是 /api/plugins/SOYSPay —— D2 只隔离页面命名空间，不迁 API。
 * 响应信封：TableDataInfo → { code, msg, rows, total }（平铺）；
 *          AjaxResult    → { code, msg, data }。
 * ================================================================== */

/** 订单分页查询：params = { pageNum, pageSize, orderNo, payee, intermediary,
 *  channel, status, createdAtFrom, createdAtTo } → { rows: PayOrderVo[], total } */
export function listErpOrders(params) {
  return request({
    url: '/erp/order/list',
    method: 'get',
    params
  })
}

/** 订单详情 → PayOrderVo */
export function getErpOrder(orderNo) {
  return request({
    url: '/erp/order/' + encodeURIComponent(orderNo),
    method: 'get'
  })
}

/** 关单（仅 PENDING → CLOSED，终态会被后端拒绝） */
export function closeErpOrder(orderNo) {
  return request({
    url: '/erp/order/' + encodeURIComponent(orderNo) + '/close',
    method: 'put'
  })
}

/** 向渠道主动查单同步状态（Mock 渠道不支持，会返回提示信息） */
export function syncErpOrder(orderNo) {
  return request({
    url: '/erp/order/' + encodeURIComponent(orderNo) + '/sync',
    method: 'put'
  })
}

/** 概览统计 → OrderStatVo */
export function statErpOrders() {
  return request({
    url: '/erp/order/stat',
    method: 'get'
  })
}

/** 渠道配置清单 → ChannelConfigVo[]（appKey 已脱敏为 appKeyMasked） */
export function listErpChannels() {
  return request({
    url: '/erp/channel/list',
    method: 'get'
  })
}

/** 修改渠道配置：appKey 留空 = 不修改；enabled / name / merchantNo / prepayUrl 可选 */
export function updateErpChannel(id, data) {
  return request({
    url: '/erp/channel/' + encodeURIComponent(id),
    method: 'put',
    data
  })
}

/* ==================================================================
 * 插件配置菜单端点（SoysPayConfigController，@ApiPermission soyspay.erp.config.*）
 * 通用「整份 config.yml 编辑器」：枚举作事实源，行级保留注释合并写回。
 * 响应信封：AjaxResult → { code, msg, data }。
 * ================================================================== */

/** 配置文件清单 → SoysPayConfigFileVo[] */
export function listConfigFiles() {
  return request({
    url: '/erp/config/files',
    method: 'get'
  })
}

/** 读取指定配置文件，返回嵌套 Map（data） */
export function loadConfigFile(file) {
  return request({
    url: '/erp/config/load',
    method: 'get',
    params: { file }
  })
}

/** 保存指定配置文件：整份嵌套 Map 行级合并写回，触发热重载 */
export function saveConfigFile(file, data) {
  return request({
    url: '/erp/config/save',
    method: 'post',
    params: { file },
    data
  })
}

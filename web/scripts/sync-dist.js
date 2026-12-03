'use strict'

/**
 * 一次构建 → 双命名空间分发（D2 页面隔离）。
 *
 *   dist/（Vue CLI 产物）
 *     ├─ 全部文件（除客户页）──→ src/main/resources/erp-dist/  → /web/plugins/SOYSPay-ERP
 *     └─ 白名单客户页          ──→ src/main/resources/dist/     → /web/plugins/SOYSPay
 *        shop.html 复制成 index.html（客户入口，绝不能把管理台 index.html 带过去）
 *
 * 两个目标目录都会先整体清空：避免历史构建残留的 static/ chunk 让「客户命名空间」
 * 继续携带管理台资源（这正是隔离要消除的东西）。
 *
 * 用法：npm run build:prod && npm run sync
 */

const fs = require('fs')
const path = require('path')

const appRoot = path.resolve(__dirname, '..')
const buildDir = path.join(appRoot, 'dist')
const resourcesDir = path.resolve(appRoot, '..', 'src', 'main', 'resources')
const erpTarget = path.join(resourcesDir, 'erp-dist')
const customerTarget = path.join(resourcesDir, 'dist')

/** 客户专用页：绝不进入 ERP 命名空间。 */
const ERP_EXCLUDE = new Set([
  'pay.html', 'pay.html.gz',
  'shop.html', 'shop.html.gz'
])

/**
 * 客户专用静态资源目录（背景图等）：
 * public/customer/** → dist/customer/**（构建直通）→ src/main/resources/dist/customer/**。
 * 同样绝不进入 erp-dist。
 */
const CUSTOMER_ASSET_DIR = 'customer'

/** 客户命名空间只保留这些顶层静态文件（不含任何 webpack chunk / 管理台资源）。 */
const CUSTOMER_WHITELIST = [
  'pay.html', 'pay.html.gz',
  '__SOYS_CONTEXT__.js', '__SOYS_CONTEXT__.js.gz',
  'favicon.ico', 'favicon.ico.gz',
  'robots.txt', 'robots.txt.gz'
]

function relativeFiles(dir, prefix) {
  const out = []
  for (const name of fs.readdirSync(dir)) {
    const full = path.join(dir, name)
    const rel = prefix ? prefix + '/' + name : name
    const stat = fs.statSync(full)
    if (stat.isDirectory()) {
      out.push.apply(out, relativeFiles(full, rel))
    } else if (stat.isFile()) {
      out.push(rel)
    }
  }
  return out
}

function resetDir(dir) {
  if (fs.existsSync(dir)) {
    fs.rmSync(dir, { recursive: true, force: true })
  }
  fs.mkdirSync(dir, { recursive: true })
}

function put(src, dst) {
  fs.mkdirSync(path.dirname(dst), { recursive: true })
  fs.copyFileSync(src, dst)
}

if (!fs.existsSync(buildDir)) {
  console.error('[sync-dist] 构建产物不存在：' + buildDir)
  console.error('[sync-dist] 请先执行 npm run build:prod')
  process.exit(1)
}

const all = relativeFiles(buildDir, '')
const names = new Set(all)

if (!names.has('index.html') || !names.has('shop.html')) {
  console.error('[sync-dist] 构建产物缺少 index.html / shop.html，请确认 public/ 完整且构建成功')
  process.exit(1)
}

// 1) ERP 管理台 → erp-dist
resetDir(erpTarget)
let erpCount = 0
for (const rel of all) {
  if (ERP_EXCLUDE.has(rel)) continue
  if (rel === CUSTOMER_ASSET_DIR || rel.startsWith(CUSTOMER_ASSET_DIR + '/')) continue
  put(path.join(buildDir, rel), path.join(erpTarget, rel))
  erpCount++
}

// 2) 客户页 → dist（shop.html 改名为 index.html）
resetDir(customerTarget)
let customerCount = 0
for (const rel of CUSTOMER_WHITELIST) {
  if (!names.has(rel)) continue
  put(path.join(buildDir, rel), path.join(customerTarget, rel))
  customerCount++
}
put(path.join(buildDir, 'shop.html'), path.join(customerTarget, 'index.html'))
customerCount++
if (names.has('shop.html.gz')) {
  put(path.join(buildDir, 'shop.html.gz'), path.join(customerTarget, 'index.html.gz'))
  customerCount++
}

// 2.1) 客户专用素材目录（递归；图片不再 gzip）
const customerAssetSrc = path.join(buildDir, CUSTOMER_ASSET_DIR)
if (fs.existsSync(customerAssetSrc)) {
  const assetFiles = relativeFiles(customerAssetSrc, CUSTOMER_ASSET_DIR)
  for (const rel of assetFiles) {
    put(path.join(buildDir, rel), path.join(customerTarget, rel))
    customerCount++
  }
}

// 3) 隔离自检：客户命名空间不得残留任何管理台 chunk 或 ERP 命名空间引用
const customerFiles = relativeFiles(customerTarget, '')
const leakedAssets = customerFiles.filter(f => f.indexOf('static/') === 0)
if (leakedAssets.length) {
  console.error('[sync-dist] 隔离失败：客户命名空间残留管理台资源 ' + leakedAssets.length + ' 个（如 ' + leakedAssets[0] + '）')
  process.exit(1)
}
const erpFiles = relativeFiles(erpTarget, '')
const leakedCustomerDir = erpFiles.filter(f => f === CUSTOMER_ASSET_DIR || f.startsWith(CUSTOMER_ASSET_DIR + '/'))
if (leakedCustomerDir.length) {
  console.error('[sync-dist] 隔离失败：ERP 命名空间残留客户素材目录 ' + leakedCustomerDir.length + ' 个（如 ' + leakedCustomerDir[0] + '）')
  process.exit(1)
}
const customerIndex = fs.readFileSync(path.join(customerTarget, 'index.html'), 'utf8')
if (customerIndex.indexOf('SOYSPay-ERP') >= 0 || customerIndex.indexOf('/static/') >= 0) {
  console.error('[sync-dist] 隔离失败：客户入口页包含管理台命名空间或 chunk 引用')
  process.exit(1)
}
const erpIndex = fs.readFileSync(path.join(erpTarget, 'index.html'), 'utf8')
if (erpIndex.indexOf('/web/plugins/SOYSPay-ERP/') < 0) {
  console.error('[sync-dist] 校验失败：ERP 入口页未使用 /web/plugins/SOYSPay-ERP/ publicPath')
  process.exit(1)
}

console.log('[sync-dist] ERP   → ' + erpTarget + ' (' + erpCount + ' 文件)')
console.log('[sync-dist] 客户  → ' + customerTarget + ' (' + customerCount + ' 文件)')
console.log('[sync-dist] 隔离自检通过：两侧命名空间零资源交叉')

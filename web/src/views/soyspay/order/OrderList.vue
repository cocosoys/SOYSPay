<template>
  <!--
    SOYSPay · 订单管理（ERP 页签 2）
    消费 SoysPayAdminController 的 /erp/order/* 端点：
      GET  /erp/order/list    分页筛选（TableDataInfo → { rows, total }）
      GET  /erp/order/stat    概览统计（AjaxResult → { data: OrderStatVo }）
      GET  /erp/order/{no}    详情
      PUT  /erp/order/{no}/close  关单（仅 PENDING）
      PUT  /erp/order/{no}/sync   向渠道查单同步
    收银台链接一律指向客户侧命名空间（契约 pageFullPrefix + '/pay.html'）。
  -->
  <div class="order-list">
    <!-- 概览 -->
    <el-row :gutter="12" class="stat-row">
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-label">今日订单</div>
          <div class="stat-value">{{ stat.todayCount }}</div>
          <div class="stat-sub">¥ {{ money(stat.todayAmount) }}</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-label">今日实收</div>
          <div class="stat-value success">¥ {{ money(stat.todayPaidAmount) }}</div>
          <div class="stat-sub">{{ stat.todayPaidCount }} 笔已支付</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-label">今日成功率</div>
          <div class="stat-value">{{ percent(stat.todaySuccessRate) }}</div>
          <div class="stat-sub">已支付 / 今日订单</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-label">待支付订单</div>
          <div class="stat-value warning">{{ stat.pendingCount }}</div>
          <div class="stat-sub">累计 {{ stat.totalCount }} 笔 · 实收 ¥ {{ money(stat.totalPaidAmount) }}</div>
        </div>
      </el-col>
    </el-row>

    <!-- 筛选 -->
    <el-form ref="queryForm" :model="queryParams" size="small" :inline="true" label-width="82px" class="query-form">
      <el-form-item label="交易码" prop="orderNo">
        <el-input v-model="queryParams.orderNo" placeholder="精确匹配" clearable style="width: 190px" />
      </el-form-item>
      <el-form-item label="收款方" prop="payee">
        <el-input v-model="queryParams.payee" placeholder="模糊匹配" clearable style="width: 160px" />
      </el-form-item>
      <el-form-item label="中间账户" prop="intermediary">
        <el-input v-model="queryParams.intermediary" placeholder="模糊匹配" clearable style="width: 160px" />
      </el-form-item>
      <el-form-item label="渠道" prop="channel">
        <el-input v-model="queryParams.channel" placeholder="渠道标识" clearable style="width: 140px" />
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="下单时间">
        <el-date-picker
          v-model="dateRange"
          type="datetimerange"
          value-format="timestamp"
          range-separator="至"
          start-placeholder="开始"
          end-placeholder="结束"
          :default-time="['00:00:00', '23:59:59']"
          style="width: 340px"
        />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="el-icon-search" size="small" @click="handleQuery">搜索</el-button>
        <el-button icon="el-icon-refresh" size="small" @click="resetQuery">重置</el-button>
        <el-button icon="el-icon-refresh-right" size="small" @click="reloadAll">刷新</el-button>
      </el-form-item>
    </el-form>

    <!-- 表格 -->
    <el-table v-loading="loading" :data="rows" border size="small" style="width: 100%">
      <el-table-column prop="orderNo" label="交易码" min-width="170" show-overflow-tooltip>
        <template slot-scope="scope"><span class="mono">{{ scope.row.orderNo }}</span></template>
      </el-table-column>
      <el-table-column prop="payee" label="收款方" min-width="120" show-overflow-tooltip />
      <el-table-column label="金额" width="110" align="right">
        <template slot-scope="scope"><span class="amount">¥ {{ money(scope.row.amount) }}</span></template>
      </el-table-column>
      <el-table-column prop="channel" label="渠道" width="100" show-overflow-tooltip />
      <el-table-column label="状态" width="96" align="center">
        <template slot-scope="scope">
          <el-tag size="mini" :type="statusType(scope.row.status)">{{ statusLabel(scope.row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="下单时间" width="158">
        <template slot-scope="scope">{{ formatTime(scope.row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="支付时间" width="158">
        <template slot-scope="scope">{{ formatTime(scope.row.paidAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right" align="center">
        <template slot-scope="scope">
          <el-button type="text" size="mini" icon="el-icon-view" @click="openDetail(scope.row)">详情</el-button>
          <el-button type="text" size="mini" icon="el-icon-link" @click="openCashier(scope.row)">收银台</el-button>
          <el-button
            v-if="scope.row.status === 'PENDING'"
            v-hasPermi="['soyspay.order.close']"
            type="text"
            size="mini"
            icon="el-icon-circle-close"
            @click="handleClose(scope.row)"
          >关单</el-button>
          <el-button
            v-hasPermi="['soyspay.order.sync']"
            type="text"
            size="mini"
            icon="el-icon-refresh"
            @click="handleSync(scope.row)"
          >同步</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      class="pager"
      background
      layout="total, sizes, prev, pager, next, jumper"
      :current-page="queryParams.pageNum"
      :page-size="queryParams.pageSize"
      :page-sizes="[10, 20, 50, 100]"
      :total="total"
      @current-change="handlePageChange"
      @size-change="handleSizeChange"
    />

    <!-- 详情 -->
    <el-dialog title="订单详情" :visible.sync="detailVisible" width="680px" append-to-body>
      <div v-if="detail" class="detail-grid">
        <div class="detail-row"><span>交易码</span><b class="mono">{{ detail.orderNo }}</b></div>
        <div class="detail-row"><span>状态</span><el-tag size="mini" :type="statusType(detail.status)">{{ statusLabel(detail.status) }}</el-tag></div>
        <div class="detail-row"><span>交易额</span><b class="amount">¥ {{ money(detail.amount) }}</b></div>
        <div class="detail-row"><span>收款方</span><b>{{ detail.payee || '—' }}</b></div>
        <div class="detail-row"><span>中间账户</span><b>{{ detail.intermediary || '—' }}</b></div>
        <div class="detail-row"><span>支付渠道</span><b>{{ detail.channel || '—' }}</b></div>
        <div class="detail-row"><span>下单时间</span><b>{{ formatTime(detail.createdAt) }}</b></div>
        <div class="detail-row"><span>支付时间</span><b>{{ formatTime(detail.paidAt) }}</b></div>
        <div class="detail-row"><span>付款方标识</span><b>{{ detail.payerId || '—' }}</b></div>
        <div class="detail-row"><span>渠道订单号</span><b class="mono">{{ detail.channelOrderNo || '—' }}</b></div>
        <div class="detail-row"><span>备注</span><b>{{ detail.note || '—' }}</b></div>
        <div class="detail-row"><span>收银台</span><b class="mono break">{{ cashierLink(detail.orderNo) }}</b></div>
      </div>
      <div slot="footer">
        <el-button @click="detailVisible = false">关 闭</el-button>
      </div>
    </el-dialog>
  </div>
</template>

<script>
import soysContext from '@/soys/context'
import {
  listErpOrders,
  getErpOrder,
  closeErpOrder,
  syncErpOrder,
  statErpOrders
} from '@/api/soyspay'

const STATUS = [
  { value: 'PENDING', label: '待支付', type: 'warning' },
  { value: 'PAID', label: '已支付', type: 'success' },
  { value: 'EXPIRED', label: '已过期', type: 'info' },
  { value: 'CLOSED', label: '已关闭', type: 'danger' }
]

/** 空统计对象：接口未返回时表格也能正常渲染（不静默伪造业务数值）。 */
function emptyStat() {
  return {
    todayCount: 0,
    todayAmount: 0,
    todayPaidCount: 0,
    todayPaidAmount: 0,
    todaySuccessRate: 0,
    pendingCount: 0,
    totalCount: 0,
    totalPaidAmount: 0
  }
}

export default {
  name: 'SoysPayOrderList',
  data() {
    return {
      loading: false,
      rows: [],
      total: 0,
      stat: emptyStat(),
      dateRange: [],
      statusOptions: STATUS,
      detailVisible: false,
      detail: null,
      queryParams: {
        pageNum: 1,
        pageSize: 10,
        orderNo: '',
        payee: '',
        intermediary: '',
        channel: '',
        status: ''
      }
    }
  },
  created() {
    this.reloadAll()
  },
  methods: {
    /** 构建查询参数：时间区间由 datetimerange 的 timestamp 数组换算成毫秒时间戳。 */
    buildParams() {
      const p = {
        pageNum: this.queryParams.pageNum,
        pageSize: this.queryParams.pageSize
      }
      const keys = ['orderNo', 'payee', 'intermediary', 'channel', 'status']
      keys.forEach(k => {
        const v = this.queryParams[k]
        if (v !== null && v !== undefined && String(v).trim() !== '') {
          p[k] = String(v).trim()
        }
      })
      if (Array.isArray(this.dateRange) && this.dateRange.length === 2) {
        p.createdAtFrom = this.dateRange[0]
        p.createdAtTo = this.dateRange[1]
      }
      return p
    },
    loadList() {
      this.loading = true
      listErpOrders(this.buildParams()).then(res => {
        this.rows = Array.isArray(res.rows) ? res.rows : []
        this.total = Number(res.total || 0)
      }).catch(() => {
        this.rows = []
        this.total = 0
      }).finally(() => {
        this.loading = false
      })
    },
    loadStat() {
      statErpOrders().then(res => {
        this.stat = Object.assign(emptyStat(), res.data || {})
      }).catch(() => {
        this.stat = emptyStat()
      })
    },
    reloadAll() {
      this.loadList()
      this.loadStat()
    },
    handleQuery() {
      this.queryParams.pageNum = 1
      this.loadList()
    },
    resetQuery() {
      this.queryParams = {
        pageNum: 1,
        pageSize: this.queryParams.pageSize,
        orderNo: '',
        payee: '',
        intermediary: '',
        channel: '',
        status: ''
      }
      this.dateRange = []
      this.reloadAll()
    },
    handlePageChange(page) {
      this.queryParams.pageNum = page
      this.loadList()
    },
    handleSizeChange(size) {
      this.queryParams.pageSize = size
      this.queryParams.pageNum = 1
      this.loadList()
    },
    openDetail(row) {
      getErpOrder(row.orderNo).then(res => {
        this.detail = res.data || null
        this.detailVisible = true
      })
    },
    handleClose(row) {
      this.$confirm('确认关闭订单 ' + row.orderNo + '？仅待支付订单可关闭，关闭后不可恢复。', '关单确认', {
        type: 'warning',
        confirmButtonText: '确定关闭',
        cancelButtonText: '取消'
      }).then(() => closeErpOrder(row.orderNo)).then(res => {
        this.$modal.msgSuccess((res && res.msg) || '订单已关闭')
        this.reloadAll()
      }).catch(() => {})
    },
    handleSync(row) {
      syncErpOrder(row.orderNo).then(res => {
        this.$modal.msgSuccess((res && res.msg) || '同步完成')
        this.reloadAll()
      }).catch(() => {})
    },
    /** 客户侧命名空间：契约 pageFullPrefix 始终指向 /web/plugins/SOYSPay。 */
    cashierLink(orderNo) {
      return soysContext.pagePrefix + '/pay.html?order=' + encodeURIComponent(orderNo)
    },
    openCashier(row) {
      window.open(this.cashierLink(row.orderNo), '_blank')
    },
    money(v) {
      const n = Number(v)
      return isNaN(n) ? '0.00' : n.toFixed(2)
    },
    percent(v) {
      const n = Number(v) || 0
      return (n * 100).toFixed(1) + '%'
    },
    statusLabel(s) {
      const hit = STATUS.find(x => x.value === s)
      return hit ? hit.label : (s || '—')
    },
    statusType(s) {
      const hit = STATUS.find(x => x.value === s)
      return hit ? hit.type : 'info'
    },
    formatTime(ms) {
      if (!ms || ms <= 0) return '—'
      const d = new Date(Number(ms))
      if (isNaN(d.getTime())) return '—'
      const p = n => (n < 10 ? '0' + n : String(n))
      return d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate())
        + ' ' + p(d.getHours()) + ':' + p(d.getMinutes()) + ':' + p(d.getSeconds())
    }
  }
}
</script>

<style scoped>
.stat-row {
  margin-bottom: 16px;
}
.stat-card {
  background: #fff;
  border: 1px solid #e6ebf2;
  border-radius: 8px;
  padding: 14px 16px;
  min-height: 92px;
}
.stat-label {
  font-size: 12px;
  color: #8492a6;
}
.stat-value {
  font-size: 24px;
  font-weight: 700;
  color: #1f2d3d;
  line-height: 1.5;
}
.stat-value.success {
  color: #1f9d55;
}
.stat-value.warning {
  color: #d97706;
}
.stat-sub {
  font-size: 12px;
  color: #97a6b8;
}
.query-form {
  padding: 12px 12px 0;
  background: #fafbfc;
  border: 1px solid #ebeef5;
  border-radius: 6px;
  margin-bottom: 14px;
}
.pager {
  margin-top: 14px;
  text-align: right;
}
.amount {
  font-weight: 600;
  color: #c2410c;
}
.mono {
  font-family: Consolas, Monaco, 'Courier New', monospace;
}
.break {
  word-break: break-all;
}
.detail-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 22px;
}
.detail-row {
  display: flex;
  align-items: baseline;
  gap: 10px;
  padding: 9px 0;
  border-bottom: 1px dashed #ebeef5;
  font-size: 13px;
}
.detail-row > span {
  min-width: 88px;
  color: #8492a6;
}
.detail-row > b {
  color: #33475b;
  font-weight: 600;
  word-break: break-all;
}
</style>

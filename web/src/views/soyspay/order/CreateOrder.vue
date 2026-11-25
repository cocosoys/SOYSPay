<template>
  <!--
    ============================================================
    SOYSPay · 收款下单页（ERP 管理台「收款下单」页签）
    ============================================================
    表单 → POST /order/create → 预下单返回交易码与收银台链接。
    收银台（客户扫码页）是 public/pay.html 的公开静态页，挂在客户侧命名空间
    /web/plugins/SOYSPay，不走本应用（客户没有 ERP 登录态）。

    D2：本组件只存在于 /web/plugins/SOYSPay-ERP 的 ERP 管理台内；
    CASHIER_PATH 取契约 pageFullPrefix（owner 插件名 → SOYSPay），
    所以生成的链接始终指向客户侧收银台，而不是 ERP 命名空间。

    挂载：index.vue（moduleRoot + '/order' 路由绑定）的 lazy 页签
    权限：soyspay.order.create（后端 @ApiPermission 强制，前端按钮同步做展示级过滤）
    ============================================================
  -->
  <div class="app-container">
    <el-card shadow="never" class="pay-card">
      <div slot="header" class="card-header">
        <div>
          <div class="title">收款下单</div>
          <div class="subtitle">生成交易码 → 打开收银台由客户扫码支付，后端状态机由 PENDING 推进到 PAID</div>
        </div>
        <el-tag v-if="mockOnly" size="small" type="warning">Mock 渠道 · 无需真实商户资质</el-tag>
      </div>

      <el-form ref="form" :model="form" :rules="rules" label-width="150px" style="max-width: 720px">
        <el-form-item label="收款方" prop="payee">
          <el-input v-model="form.payee" placeholder="如：邰金龙的小店" maxlength="64" clearable />
        </el-form-item>

        <el-form-item label="中间交易所账户" prop="intermediary">
          <el-input v-model="form.intermediary" placeholder="聚合商子商户结算标识（资金接收方），如 MCH-xxxxxx" maxlength="64" clearable />
          <div class="field-tip">该字段用于对账归属，Mock 渠道可留空</div>
        </el-form-item>

        <el-form-item label="交易额（元）" prop="amount">
          <el-input-number
            v-model="form.amount"
            :min="0.01"
            :max="9999999.99"
            :precision="2"
            :step="1"
            controls-position="right"
            style="width: 220px"
          />
        </el-form-item>

        <el-form-item label="支付渠道" prop="channel">
          <el-select v-model="form.channel" placeholder="请选择支付渠道" style="width: 260px" :loading="channelLoading">
            <el-option
              v-for="item in channels"
              :key="item.channel"
              :label="item.name + (item.mock === 'true' ? '（模拟）' : '')"
              :value="item.channel"
            />
          </el-select>
          <div class="field-tip">渠道列表由后端 GET /channels 下发；未接入真实聚合商的渠道不会出现在此列表</div>
        </el-form-item>

        <el-form-item label="备注">
          <el-input v-model="form.note" placeholder="订单说明（可选）" maxlength="128" />
        </el-form-item>

        <el-form-item>
          <el-button
            v-hasPermi="['soyspay.order.create']"
            type="primary"
            icon="el-icon-s-order"
            :loading="submitting"
            @click="handleSubmit"
          >生成交易码</el-button>
          <el-button icon="el-icon-refresh" @click="resetForm">重置</el-button>
        </el-form-item>
      </el-form>

      <!-- 下单结果：交易码 + 收银台链接（客户在这台机器上没有登录态，链接必须可直接打开） -->
      <el-alert
        v-if="result"
        type="success"
        :closable="false"
        show-icon
        title="下单成功，请把收银台链接交给客户（或在本机打开完成模拟支付）"
      >
        <div class="result">
          <div class="result-row">
            <span class="label">交易码</span>
            <span class="value mono">{{ result.orderNo }}</span>
            <el-button type="text" icon="el-icon-document-copy" @click="copy(result.orderNo)">复制</el-button>
          </div>
          <div class="result-row">
            <span class="label">收款方</span>
            <span class="value">{{ result.payee || '—' }}</span>
          </div>
          <div class="result-row">
            <span class="label">交易额</span>
            <span class="value amount">¥ {{ formatAmount(result.amount) }}</span>
          </div>
          <div class="result-row">
            <span class="label">收银台</span>
            <span class="value mono break">{{ cashierUrl }}</span>
            <el-button type="text" icon="el-icon-document-copy" @click="copy(cashierUrl)">复制</el-button>
            <el-button type="text" icon="el-icon-link" @click="openCashier">打开</el-button>
          </div>
        </div>
      </el-alert>

      <div class="foot-hint">
        流程：填写信息 → 生成交易码（后端预下单并落盘 orders/&lt;交易码&gt;.properties）→
        客户在收银台完成支付 / 点「模拟支付」→ 渠道回调把订单推进为 <code>PAID</code>。
        接入真实聚合商后仅需新增 ChannelAdapter，本页无需改动。
      </div>
    </el-card>
  </div>
</template>

<script>
import { createOrder, listChannels } from '@/api/soyspay'
import soysContext from '@/soys/context'

/** 收银台页面挂载路径：与后端 MockAdapter.CASHIER_PATH 同源，前缀取契约 pageFullPrefix（owner 插件名）。 */
const CASHIER_PATH = soysContext.pagePrefix + '/pay.html'

export default {
  name: 'SoysPayOrderCreate',
  data() {
    return {
      channelLoading: false,
      submitting: false,
      channels: [],
      result: null,
      form: {
        payee: '',
        intermediary: '',
        amount: undefined,
        channel: '',
        note: ''
      },
      rules: {
        payee: [{ required: true, message: '收款方不能为空', trigger: 'blur' }],
        amount: [{ required: true, message: '交易额不能为空', trigger: 'blur' }],
        channel: [{ required: true, message: '请选择支付渠道', trigger: 'change' }]
      }
    }
  },
  computed: {
    /** 当前可用渠道是否全为 Mock（决定头部提示，纯展示，不参与判定） */
    mockOnly() {
      return this.channels.length > 0 && this.channels.every(c => c.mock === 'true')
    },
    /** 收银台完整链接（后端返回的 cashierUrl 已带 order 参数时优先用它） */
    cashierUrl() {
      if (!this.result) return ''
      if (this.result.cashierUrl) return this.result.cashierUrl
      return CASHIER_PATH + '?order=' + encodeURIComponent(this.result.orderNo)
    }
  },
  created() {
    this.loadChannels()
  },
  methods: {
    /** 拉取可用渠道（后端 GET /channels，匿名端点，登录态下同样可调） */
    loadChannels() {
      this.channelLoading = true
      listChannels().then(res => {
        this.channels = Array.isArray(res.data) ? res.data : []
        if (!this.form.channel && this.channels.length) {
          this.form.channel = this.channels[0].channel
        }
      }).catch(() => {
        this.channels = []
      }).finally(() => {
        this.channelLoading = false
      })
    },
    /** 提交下单 */
    handleSubmit() {
      this.$refs.form.validate(valid => {
        if (!valid) return
        this.submitting = true
        const payload = {
          payee: (this.form.payee || '').trim(),
          intermediary: (this.form.intermediary || '').trim(),
          // 金额按后端 BigDecimal 契约传字符串（两位小数），避免浮点二进制误差
          amount: this.formatAmount(this.form.amount),
          channel: this.form.channel,
          note: (this.form.note || '').trim()
        }
        createOrder(payload).then(res => {
          this.result = res.data || null
          this.$modal.msgSuccess('下单成功，交易码 ' + (this.result && this.result.orderNo ? this.result.orderNo : ''))
        }).catch(() => {
          // 错误提示已由 request 拦截器统一处理（401 弹登录窗 / 500 弹 Message）
        }).finally(() => {
          this.submitting = false
        })
      })
    },
    /** 金额格式化：固定两位小数 */
    formatAmount(n) {
      const v = Number(n)
      return isNaN(v) ? '0.00' : v.toFixed(2)
    },
    /** 复制到剪贴板（无 clipboard API 时退回临时 textarea） */
    copy(text) {
      if (!text) return
      if (navigator.clipboard && window.isSecureContext) {
        navigator.clipboard.writeText(String(text)).then(() => this.$modal.msgSuccess('已复制')).catch(() => this.copyFallback(text))
      } else {
        this.copyFallback(text)
      }
    },
    copyFallback(text) {
      const el = document.createElement('textarea')
      el.value = String(text)
      el.style.position = 'fixed'
      el.style.opacity = '0'
      document.body.appendChild(el)
      el.select()
      try {
        document.execCommand('copy')
        this.$modal.msgSuccess('已复制')
      } catch (e) {
        this.$modal.msgError('复制失败，请手动选择文本')
      }
      document.body.removeChild(el)
    },
    /** 打开收银台（客户在自己设备上打开同一链接即可支付） */
    openCashier() {
      if (!this.cashierUrl) return
      window.open(this.cashierUrl, '_blank')
    },
    /** 重置表单（保留渠道默认值，便于连续下单） */
    resetForm() {
      this.$refs.form.resetFields()
      this.result = null
      this.form.amount = undefined
      if (this.channels.length && !this.form.channel) {
        this.form.channel = this.channels[0].channel
      }
    }
  }
}
</script>

<style scoped>
.pay-card >>> .el-card__header {
  padding: 16px 20px;
}
.card-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}
.title {
  font-size: 17px;
  font-weight: 600;
  color: #14202c;
  line-height: 1.4;
}
.subtitle {
  margin-top: 4px;
  font-size: 13px;
  color: #7b8a99;
  line-height: 1.5;
}
.field-tip {
  margin-top: 4px;
  font-size: 12px;
  color: #94a3b3;
  line-height: 1.5;
}
.result {
  margin-top: 6px;
  line-height: 1.9;
}
.result-row {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 13px;
  color: #33475b;
}
.result-row .label {
  min-width: 72px;
  color: #7b8a99;
}
.result-row .value.amount {
  font-weight: 700;
  color: #c2410c;
}
.result-row .mono {
  font-family: Consolas, Monaco, 'Courier New', monospace;
}
.result-row .break {
  word-break: break-all;
}
.foot-hint {
  margin-top: 18px;
  padding-top: 14px;
  border-top: 1px dashed #dcdfe6;
  font-size: 12px;
  color: #909399;
  line-height: 1.7;
}
.foot-hint code {
  background: #f5f7fa;
  border-radius: 4px;
  padding: 1px 5px;
  color: #c2410c;
}
</style>

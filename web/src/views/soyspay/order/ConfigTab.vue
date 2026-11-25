<template>
  <!--
    ============================================================
    SOYSPay · 插件配置（整份 config.yml 编辑器）
    数据驱动：后端 SoysPayConfigFile 枚举（事实源）→ /erp/config/* 端点
    保存走 ConfigYamlWriter 行级合并，保留注释与未触及的段。
    ============================================================
  -->
  <config-layout
    ref="layout"
    :title="'插件配置'"
    :file="fileId + '.yml'"
    :dirty="dirty"
    :loading="loading"
    :saving="saving"
    :help-map="helpMap"
    @reload="reload"
    @save="save">
    <div v-if="ready">
      <el-card>
        <div slot="header">通知 / 回调</div>
        <el-form label-width="170px" label-position="right">
          <el-form-item label="回调公网基础地址">
            <el-input
              v-model="model.notify['public-base-url']"
              placeholder="留空 = 自动使用网关对外地址（scheme://host[:port]/api/plugins/SOYSPay）" />
            <div class="field-hint">聚合商异步回调收币通知的对外可达地址；留空由框架按网关地址自动拼 /notify/&lt;channel&gt;。</div>
          </el-form-item>
        </el-form>
      </el-card>

      <el-card>
        <div slot="header">订单</div>
        <el-form label-width="170px" label-position="right">
          <el-form-item label="订单有效期(秒)">
            <el-input-number
              :value="typeof model.order['expire-seconds'] === 'number' ? model.order['expire-seconds'] : 600"
              :min="60"
              :max="86400"
              :step="60"
              @change="v => onExpireChange(v)" />
            <div class="field-hint">收款二维码/订单的过期时间；超时未支付自动失效。默认 600 秒，保存后立即热重载生效。</div>
          </el-form-item>
        </el-form>
      </el-card>

      <el-card v-for="(ch, id) in model.channels" :key="id">
        <div slot="header">
          渠道：{{ id }} <el-tag size="mini" type="info">{{ ch.type || '未知' }}</el-tag>
        </div>
        <el-form label-width="170px" label-position="right">
          <el-form-item label="启用">
            <el-switch v-model="ch.enabled" />
          </el-form-item>
          <el-form-item label="显示名">
            <el-input v-model="ch.name" placeholder="如：模拟支付（开发联调）" />
          </el-form-item>
          <el-form-item label="商户号">
            <el-input v-model="ch['merchant-no']" placeholder="聚合商商户号" />
          </el-form-item>
          <el-form-item label="密钥(app-key)">
            <el-input v-model="ch['app-key']" type="password" show-password placeholder="留空 = 不修改（密钥不可擦除）" />
          </el-form-item>
          <el-form-item label="预下单地址">
            <el-input v-model="ch['prepay-url']" placeholder="如：https://api.example.com/prepay" />
          </el-form-item>
        </el-form>
      </el-card>

      <el-empty v-if="!Object.keys(model.channels || {}).length" description="当前没有可编辑的支付渠道" />
    </div>
    <el-empty v-else description="配置加载中…" />
  </config-layout>
</template>

<script>
import ConfigLayout from '@/views/soyspay/components/ConfigLayout'
import configPage from '@/views/soyspay/mixins/configPage'

export default {
  name: 'SoysPayConfigTab',
  components: { ConfigLayout },
  mixins: [configPage],
  data() {
    return {
      ready: false,
      fileId: 'config',
      helpMap: {
        '回调公网基础地址': '聚合商异步回调收币通知的对外可达地址（基本强制 HTTPS 且需公网可达）。留空时框架按网关对外地址自动拼接回调路径。',
        '订单有效期(秒)': '收款订单/二维码的过期秒数；超时未支付将自动失效，客户端轮询会拿到已过期状态。',
        '启用': '是否启用该支付渠道。关闭后下单必须指定其它可用渠道。',
        '显示名': '渠道在管理台与收银台展示的名称。',
        '商户号': '聚合商分配的商户编号，拼预下单参数时使用。',
        '密钥(app-key)': '渠道通信密钥。保存时留空表示不修改，避免误擦除已配置密钥。',
        '预下单地址': '聚合商「统一下单 / 预下单」接口地址，由对应适配器用来发起支付。'
      }
    }
  },
  watch: {
    // 异步数据到达后补齐对象链（只补对象、不造标量），再放行渲染，避免深链空值白屏
    model(d) {
      if (d && typeof d === 'object') {
        this.ensureSkeleton(d)
        this.ready = true
        // v-if="ready" 让 ConfigLayout.mounted() 时插槽里还没有 el-card，
        // 需等 DOM 更新后重建左侧电梯导航与右侧帮助面板
        this.$nextTick(() => {
          const layout = this.$refs.layout
          if (layout && typeof layout.buildAnchors === 'function') layout.buildAnchors()
        })
      }
    }
  },
  methods: {
    // 只保证模板深链访问到的“对象链”存在；缺节也能显示并可补录，绝不臆造标量值
    ensureSkeleton(d) {
      const ensure = (p, k) => {
        if (!p[k] || typeof p[k] !== 'object') p[k] = {}
        return p[k]
      }
      ensure(d, 'notify')
      ensure(d, 'order')
      ensure(d, 'channels')
    },
    onExpireChange(v) {
      // el-input-number 清空会回传 NaN，忽略；否则写入数值
      if (typeof v === 'number' && !isNaN(v)) {
        this.$set(this.model.order, 'expire-seconds', v)
      }
    }
  }
}
</script>

<style scoped>
.field-hint {
  font-size: 12px;
  color: #909399;
  line-height: 1.5;
  margin-top: 4px;
}
</style>

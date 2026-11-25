<template>
  <!--
    SOYSPay · 渠道配置（ERP 页签 3）
      GET /erp/channel/list  → ChannelConfigVo[]（appKey 脱敏为 appKeyMasked）
      PUT /erp/channel/{id}  → 行级改写 config.yml + 热重载
    appKey 留空 = 不修改（后端 ChannelConfigWriter 明确「密钥不可擦除」），
    因此编辑框永远不回填真实密钥，只展示列表里的脱敏值。
  -->
  <div class="channel-config">
    <el-alert
      class="tip"
      type="warning"
      :closable="false"
      show-icon
      title="修改后即时热重载"
      description="保存会行级改写 config.yml（保留注释与引号）、重载 Bukkit 配置并重新装载渠道；修改 enabled 会立即影响下单页的可选渠道。appKey 留空表示不修改。"
    />

    <el-table v-loading="loading" :data="rows" border size="small" style="width: 100%">
      <el-table-column prop="id" label="渠道标识" width="140" show-overflow-tooltip>
        <template slot-scope="scope"><span class="mono">{{ scope.row.id }}</span></template>
      </el-table-column>
      <el-table-column prop="name" label="显示名称" min-width="150" show-overflow-tooltip />
      <el-table-column prop="type" label="适配器类型" width="130" show-overflow-tooltip />
      <el-table-column label="启用" width="90" align="center">
        <template slot-scope="scope">
          <el-tag size="mini" :type="scope.row.enabled ? 'success' : 'info'">{{ scope.row.enabled ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="merchantNo" label="商户号" min-width="150" show-overflow-tooltip />
      <el-table-column prop="appKeyMasked" label="密钥（脱敏）" min-width="170" show-overflow-tooltip>
        <template slot-scope="scope"><span class="mono">{{ scope.row.appKeyMasked || '—' }}</span></template>
      </el-table-column>
      <el-table-column prop="prepayUrl" label="预下单地址" min-width="200" show-overflow-tooltip />
      <el-table-column label="操作" width="100" fixed="right" align="center">
        <template slot-scope="scope">
          <el-button
            v-hasPermi="['soyspay.channel.edit']"
            type="text"
            size="mini"
            icon="el-icon-edit"
            @click="openEdit(scope.row)"
          >编辑</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="foot">
      <el-button icon="el-icon-refresh" size="small" @click="loadList">刷新</el-button>
      <span class="hint">新增渠道需在 config.yml 的 channels 下添加配置块；本页只修改已有渠道，不会自动创建新块。</span>
    </div>

    <el-dialog title="编辑渠道配置" :visible.sync="editVisible" width="560px" append-to-body>
      <el-form ref="editForm" :model="form" :rules="rules" label-width="110px" size="small">
        <el-form-item label="渠道标识">
          <span class="mono">{{ form.id }}</span>
          <span class="hint">（不可修改）</span>
        </el-form-item>
        <el-form-item label="适配器类型">
          <span class="mono">{{ form.type }}</span>
          <span class="hint">（不可修改）</span>
        </el-form-item>
        <el-form-item label="显示名称" prop="name">
          <el-input v-model="form.name" placeholder="渠道显示名称" maxlength="64" clearable />
        </el-form-item>
        <el-form-item label="是否启用" prop="enabled">
          <el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" />
        </el-form-item>
        <el-form-item label="商户号" prop="merchantNo">
          <el-input v-model="form.merchantNo" placeholder="聚合商子商户号" maxlength="128" clearable />
        </el-form-item>
        <el-form-item label="预下单地址" prop="prepayUrl">
          <el-input v-model="form.prepayUrl" placeholder="https://..." maxlength="256" clearable />
        </el-form-item>
        <el-form-item label="密钥 appKey" prop="appKey">
          <el-input v-model="form.appKey" type="password" placeholder="留空 = 不修改" maxlength="256" show-password clearable />
          <div class="hint">当前：{{ form.appKeyMasked || '未配置' }}。留空不会擦除已有密钥。</div>
        </el-form-item>
      </el-form>
      <div slot="footer">
        <el-button size="small" @click="editVisible = false">取 消</el-button>
        <el-button type="primary" size="small" :loading="submitting" @click="submit">保 存</el-button>
      </div>
    </el-dialog>
  </div>
</template>

<script>
import { listErpChannels, updateErpChannel } from '@/api/soyspay'

export default {
  name: 'SoysPayChannelConfig',
  data() {
    return {
      loading: false,
      submitting: false,
      rows: [],
      editVisible: false,
      form: {
        id: '',
        type: '',
        name: '',
        enabled: false,
        merchantNo: '',
        prepayUrl: '',
        appKey: '',
        appKeyMasked: ''
      },
      rules: {
        name: [{ required: true, message: '显示名称不能为空', trigger: 'blur' }]
      }
    }
  },
  created() {
    this.loadList()
  },
  methods: {
    loadList() {
      this.loading = true
      listErpChannels().then(res => {
        this.rows = Array.isArray(res.data) ? res.data : []
      }).catch(() => {
        this.rows = []
      }).finally(() => {
        this.loading = false
      })
    },
    openEdit(row) {
      this.form = {
        id: row.id,
        type: row.type,
        name: row.name || '',
        enabled: !!row.enabled,
        merchantNo: row.merchantNo || '',
        prepayUrl: row.prepayUrl || '',
        // 绝不回填真实密钥；留空 = 后端不修改
        appKey: '',
        appKeyMasked: row.appKeyMasked || ''
      }
      this.editVisible = true
      this.$nextTick(() => {
        if (this.$refs.editForm) this.$refs.editForm.clearValidate()
      })
    },
    submit() {
      this.$refs.editForm.validate(valid => {
        if (!valid) return
        this.submitting = true
        const payload = {
          name: (this.form.name || '').trim(),
          enabled: !!this.form.enabled,
          merchantNo: this.form.merchantNo || '',
          prepayUrl: this.form.prepayUrl || '',
          appKey: this.form.appKey || ''
        }
        updateErpChannel(this.form.id, payload).then(res => {
          this.$modal.msgSuccess((res && res.msg) || '渠道配置已保存')
          this.editVisible = false
          this.loadList()
        }).catch(() => {}).finally(() => {
          this.submitting = false
        })
      })
    }
  }
}
</script>

<style scoped>
.tip {
  margin-bottom: 14px;
}
.foot {
  margin-top: 14px;
  display: flex;
  align-items: center;
  gap: 12px;
}
.hint {
  font-size: 12px;
  color: #97a6b8;
  line-height: 1.6;
}
.mono {
  font-family: Consolas, Monaco, 'Courier New', monospace;
}
</style>

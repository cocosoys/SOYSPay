<template>
  <!--
    ============================================================
    SOYSPay · ERP 管理台入口（D2：独立命名空间 /web/plugins/SOYSPay-ERP）
    ============================================================
    路由：moduleRoot + '/order'（moduleRoot = 契约 erpModuleRoot = /soyspayerp）
    菜单：收款管理(M，MCERP 自动生成) → 收款订单(C)

    本页只挂 ERP 管理台；客户侧「商城入口 / 收银台 pay.html」在
    /web/plugins/SOYSPay 命名空间，由 src/main/resources/dist 独立托管，
    与本页零资源交叉。API 仍走契约 apiFullPrefix = /api/plugins/SOYSPay。

    三个页签都 lazy：只在首次激活时创建组件并拉数据。
    ============================================================
  -->
  <div class="app-container">
    <el-alert
      class="ns-hint"
      type="info"
      :closable="false"
      show-icon
      title="ERP 管理台"
      description="收款下单 / 订单管理 / 渠道配置。客户扫码收银台位于独立的客户页面命名空间，本页不包含任何客户侧页面资源。"
    />

    <el-tabs v-model="activeTab" type="border-card" class="pay-tabs">
      <el-tab-pane label="收款下单" name="create" lazy>
        <CreateOrder />
      </el-tab-pane>
      <el-tab-pane label="订单管理" name="orders" lazy>
        <OrderList />
      </el-tab-pane>
      <el-tab-pane label="渠道配置" name="channels" lazy>
        <ChannelConfig />
      </el-tab-pane>
      <el-tab-pane label="配置管理" name="config" lazy>
        <ConfigTab />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script>
import CreateOrder from './CreateOrder'
import OrderList from './OrderList'
import ChannelConfig from './ChannelConfig'
import ConfigTab from './ConfigTab'

export default {
  name: 'SoysPayAdminConsole',
  components: { CreateOrder, OrderList, ChannelConfig, ConfigTab },
  data() {
    return {
      activeTab: 'create'
    }
  }
}
</script>

<style scoped>
.ns-hint {
  margin-bottom: 14px;
}
.pay-tabs {
  min-height: 420px;
}
</style>

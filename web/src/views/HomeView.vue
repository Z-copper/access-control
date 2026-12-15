<script setup lang="ts">
import { onMounted, ref } from 'vue'
import {
  fetchBookingRules,
  fetchConfigCheck,
  fetchDbHealth,
  fetchHealth,
  type BookingRules,
  type ConfigCheckInfo,
  type DbHealthInfo,
  type HealthInfo
} from '@/api/system'
import { ApiError } from '@/api/http'

const loading = ref(false)
const health = ref<HealthInfo | null>(null)
const dbHealth = ref<DbHealthInfo | null>(null)
const configCheck = ref<ConfigCheckInfo | null>(null)
const rules = ref<BookingRules | null>(null)
const errorMessage = ref<string | null>(null)
const errorTraceId = ref<string | null>(null)

async function load() {
  loading.value = true
  errorMessage.value = null
  errorTraceId.value = null
  try {
    health.value = await fetchHealth()
    dbHealth.value = await fetchDbHealth()
    configCheck.value = await fetchConfigCheck()
    rules.value = await fetchBookingRules()
  } catch (error) {
    if (error instanceof ApiError) {
      errorMessage.value = error.message
      errorTraceId.value = error.traceId
    } else {
      errorMessage.value = '加载失败，请查看浏览器控制台'
    }
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div v-loading="loading">
    <el-alert v-if="errorMessage" type="error" :closable="false" show-icon class="block">
      <template #title>{{ errorMessage }}</template>
      <template #default v-if="errorTraceId">traceId：{{ errorTraceId }}</template>
    </el-alert>

    <el-row :gutter="16" class="block">
      <el-col :span="8">
        <el-card shadow="never">
          <template #header>后端服务</template>
          <el-descriptions :column="1" size="small" border>
            <el-descriptions-item label="状态">{{ health?.status ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="应用">{{ health?.application ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="版本">{{ health?.version ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="Profile">{{ health?.profile ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="Java">{{ health?.javaVersion ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="服务器时间">{{ health?.serverTime ?? '-' }}</el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>

      <el-col :span="8">
        <el-card shadow="never">
          <template #header>数据库连通性</template>
          <el-descriptions :column="1" size="small" border>
            <el-descriptions-item label="连接">
              <el-tag :type="dbHealth?.connected ? 'success' : 'danger'" size="small">
                {{ dbHealth?.connected ? '已连接' : '未连接' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="数据库">{{ dbHealth?.database ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="版本">{{ dbHealth?.productVersion ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="表数量">{{ dbHealth?.tableCount ?? 0 }}</el-descriptions-item>
            <el-descriptions-item label="耗时">{{ dbHealth?.latencyMs ?? '-' }} ms</el-descriptions-item>
            <el-descriptions-item label="说明">{{ dbHealth?.message ?? '正常' }}</el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>

      <el-col :span="8">
        <el-card shadow="never">
          <template #header>配置自检（不显示取值）</template>
          <el-descriptions :column="1" size="small" border>
            <el-descriptions-item label="DEEPSEEK_API_KEY">
              <el-tag :type="configCheck?.deepseekApiKeyPresent ? 'success' : 'info'" size="small">
                {{ configCheck?.deepseekApiKeyPresent ? '已提供' : '未提供' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="JWT_SECRET">
              <el-tag :type="configCheck?.jwtSecretPresent ? 'success' : 'info'" size="small">
                {{ configCheck?.jwtSecretPresent ? '已提供' : '未提供' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="PASSWORD_DERIVE_SECRET">
              <el-tag :type="configCheck?.passwordSecretPresent ? 'success' : 'info'" size="small">
                {{ configCheck?.passwordSecretPresent ? '已提供' : '未提供' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="WECHAT_APP_ID">
              <el-tag :type="configCheck?.wechatAppIdPresent ? 'success' : 'info'" size="small">
                {{ configCheck?.wechatAppIdPresent ? '已提供' : '未提供' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="模型">{{ configCheck?.deepseekModel ?? '-' }}</el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never" class="block">
      <template #header>
        <div class="card-header">
          <span>预约规则（只读，来自 room_type 与休息时间配置）</span>
          <el-button text type="primary" @click="load">重新加载</el-button>
        </div>
      </template>
      <el-descriptions :column="3" size="small" border class="block">
        <el-descriptions-item label="休息开始（含）">{{ rules?.restStart ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="休息结束（不含）">{{ rules?.restEnd ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="规则版本">{{ rules?.policyVersion ?? '-' }}</el-descriptions-item>
      </el-descriptions>
      <el-table :data="rules?.roomTypes ?? []" size="small" border>
        <el-table-column prop="typeName" label="类型" width="100" />
        <el-table-column prop="typeCode" label="编码" width="110" />
        <el-table-column label="需审核" width="90">
          <template #default="{ row }">{{ row.requiresApproval ? '是' : '否' }}</template>
        </el-table-column>
        <el-table-column prop="maxDurationMinutes" label="最长(分)" width="100" />
        <el-table-column prop="slotMinutes" label="粒度(分)" width="100" />
        <el-table-column prop="dailyLimit" label="每日上限" width="100" />
        <el-table-column prop="cancelBeforeMinutes" label="取消截止(分)" width="120" />
        <el-table-column prop="passwordEarlyMinutes" label="密码提前(分)" width="120" />
        <el-table-column prop="checkinDeadlineMinutes" label="签到截止(分)" width="120" />
        <el-table-column prop="receiptTtlSeconds" label="回执(秒)" width="100" />
      </el-table>
      <el-alert v-if="rules?.pendingNote" type="warning" :closable="false" show-icon class="block"
        :title="rules.pendingNote" />
    </el-card>
  </div>
</template>

<style scoped>
.block {
  margin-bottom: 16px;
}
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
</style>

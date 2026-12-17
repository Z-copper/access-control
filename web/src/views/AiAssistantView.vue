<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  chatAi,
  createAiDraft,
  confirmAiDraft,
  type AiAnswerVo,
  type AiDraftVo,
  type AiReservationDraftConfirmPayload
} from '@/api/ai'
import { newIdempotencyKey } from '@/api/reservation'
import { ApiError } from '@/api/http'

const SOURCE_LABEL: Record<string, string> = {
  RULES: '预约规则', MY_RESERVATIONS: '我的预约', MY_VIOLATIONS: '我的违约'
}
const STATUS_LABEL: Record<string, string> = {
  NEEDS_INFO: '信息不完整', PENDING: '待确认', CONFIRMED: '已确认', EXPIRED: '已过期', CANCELLED: '已取消'
}
const MISSING_LABEL: Record<string, string> = {
  roomType: '房间类型', desiredStartAt: '开始时间', desiredEndAt: '结束时间'
}

function errorText(error: unknown): string {
  return error instanceof ApiError ? error.message : '操作失败，请稍后重试'
}

// ---------------- 只读咨询 ----------------
const chatForm = reactive({ message: '', intent: '' })
const chatLoading = ref(false)
const chatResult = ref<AiAnswerVo | null>(null)
const chatError = ref<string | null>(null)
const itemsText = computed(() => (chatResult.value ? JSON.stringify(chatResult.value.items, null, 2) : ''))

async function sendChat() {
  chatResult.value = null
  chatError.value = null
  if (!chatForm.message.trim()) {
    chatError.value = '请输入问题'
    return
  }
  chatLoading.value = true
  try {
    chatResult.value = await chatAi({
      message: chatForm.message.trim(), intent: chatForm.intent || undefined, page: 1, pageSize: 10
    })
  } catch (error) {
    chatError.value = errorText(error)
  } finally {
    chatLoading.value = false
  }
}

// ---------------- 预约草稿 ----------------
const draftForm = reactive({ message: '', roomType: '', startAt: '', endAt: '' })
const draftLoading = ref(false)
const draftResult = ref<AiDraftVo | null>(null)
const draftError = ref<string | null>(null)
const confirmForm = reactive({
  roomId: '', startAt: '', endAt: '', groupName: '', eventName: '', expectedPeople: 2
})
const confirmLoading = ref(false)
const confirmKey = ref('')
const confirmResult = ref<{ resultType: string; resultId: string; status: string } | null>(null)

const isActivityDraft = computed(() => draftResult.value?.roomType === 'ACTIVITY')
const selectedRoom = computed(() =>
  (draftResult.value?.candidates || []).find((item) => item.roomId === confirmForm.roomId))

function toInputTime(value: string | null | undefined): string {
  return value ? value.slice(0, 19) : ''
}

async function generateDraft() {
  if (draftLoading.value || confirmLoading.value) {
    return
  }
  draftResult.value = null
  confirmResult.value = null
  confirmKey.value = ''
  draftError.value = null
  if (!draftForm.message.trim()) {
    draftError.value = '请描述预约需求'
    return
  }
  draftLoading.value = true
  try {
    const result = await createAiDraft({
      message: draftForm.message.trim(),
      roomType: draftForm.roomType || undefined,
      desiredStartAt: draftForm.startAt || undefined,
      desiredEndAt: draftForm.endAt || undefined
    }, newIdempotencyKey())
    draftResult.value = result
    if (result.status === 'NEEDS_INFO') {
      ElMessage.warning('还缺少：' + (result.missingFields || [])
        .map((field) => MISSING_LABEL[field] || field).join('、'))
      return
    }
    confirmForm.roomId = result.candidates && result.candidates.length > 0 ? result.candidates[0].roomId : ''
    confirmForm.startAt = toInputTime(result.desiredStartAt)
    confirmForm.endAt = toInputTime(result.desiredEndAt)
    confirmForm.groupName = ''
    confirmForm.eventName = ''
    confirmForm.expectedPeople = 2
    confirmKey.value = newIdempotencyKey()
    ElMessage.success('草稿已生成（10 分钟内有效），请确认房间与时间后提交')
  } catch (error) {
    draftError.value = errorText(error)
  } finally {
    draftLoading.value = false
  }
}

async function submitDraft() {
  if (draftLoading.value || confirmLoading.value) {
    return
  }
  if (!draftResult.value?.draftId) {
    return
  }
  if (!confirmForm.roomId || !confirmForm.startAt || !confirmForm.endAt) {
    ElMessage.warning('请选择候选房间并填写起止时间')
    return
  }
  if (isActivityDraft.value && (!confirmForm.groupName.trim() || !confirmForm.eventName.trim())) {
    ElMessage.warning('活动室申请需填写社团名称、活动名称与预计人数')
    return
  }
  confirmLoading.value = true
  try {
    const payload: AiReservationDraftConfirmPayload = {
      roomId: Number(confirmForm.roomId), startAt: confirmForm.startAt, endAt: confirmForm.endAt
    }
    if (isActivityDraft.value) {
      payload.groupName = confirmForm.groupName.trim()
      payload.eventName = confirmForm.eventName.trim()
      payload.expectedPeople = confirmForm.expectedPeople
    }
    const result = await confirmAiDraft(draftResult.value.draftId, payload, confirmKey.value)
    confirmResult.value = result
    ElMessage.success(result.resultType === 'RESERVATION'
      ? `已生成预约（ID ${result.resultId}），请到“我的预约”查看密码`
      : `已生成待审核的活动室申请（ID ${result.resultId}），请在“活动室申请”查看审核结果`)
  } catch (error) {
    ElMessage.error(errorText(error))
  } finally {
    confirmLoading.value = false
  }
}
</script>

<template>
  <div>
    <el-alert type="info" :closable="false" class="block"
      title="AI 只查询公开规则与您本人的预约/违约数据，不提供开门密码或设备凭证；AI 草稿不直接写入预约，确认时仍按原预约/申请规则校验。" />

    <el-card shadow="never" class="block">
      <template #header><span>只读咨询</span></template>
      <el-form label-width="90px">
        <el-form-item label="问题">
          <el-input v-model="chatForm.message" type="textarea" :rows="2" maxlength="2000" show-word-limit
            placeholder="例如：自习间怎么预约？我的预约有哪些？我有违约记录吗？" />
        </el-form-item>
        <el-form-item label="查询类型">
          <el-select v-model="chatForm.intent" style="width: 220px">
            <el-option label="自动判断" value="" />
            <el-option label="预约规则" value="RULES" />
            <el-option label="我的预约" value="MY_RESERVATIONS" />
            <el-option label="我的违约" value="MY_VIOLATIONS" />
          </el-select>
          <el-button type="primary" class="send-btn" :loading="chatLoading" @click="sendChat">发送</el-button>
        </el-form-item>
      </el-form>
      <el-alert v-if="chatError" :title="chatError" type="error" :closable="false" show-icon />
      <div v-if="chatResult" class="result">
        <el-tag size="small">{{ SOURCE_LABEL[chatResult.source] || chatResult.source }}</el-tag>
        <el-tag size="small" type="info" class="meta-tag">查询时间：{{ chatResult.queriedAt.slice(0, 19).replace('T', ' ') }}</el-tag>
        <el-tag v-if="chatResult.degraded" size="small" type="warning" class="meta-tag">AI 降级：以下为系统查询结果</el-tag>
        <el-alert v-if="chatResult.source !== 'RULES'" type="info" :closable="false" show-icon class="result-page-note"
          title="这里只展示第一页，最多 10 条；完整记录和状态请以对应的列表页面为准。" />
        <div class="answer">{{ chatResult.answer }}</div>
        <el-collapse class="items">
          <el-collapse-item :title="`查询条目（${chatResult.items.length} 条）`">
            <pre class="json">{{ itemsText }}</pre>
          </el-collapse-item>
        </el-collapse>
      </div>
    </el-card>

    <el-card shadow="never">
      <template #header><span>AI 预约草稿</span></template>
      <el-form label-width="90px">
        <el-form-item label="需求描述">
          <el-input v-model="draftForm.message" type="textarea" :rows="2" maxlength="2000" show-word-limit
            placeholder="例如：帮我预约明天上午 10 点到 11 点的自习间" />
        </el-form-item>
        <el-form-item label="房间类型">
          <el-select v-model="draftForm.roomType" clearable style="width: 180px">
            <el-option label="自习间" value="STUDY" />
            <el-option label="活动室" value="ACTIVITY" />
          </el-select>
          <el-text type="info" size="small" class="tip">可留空由 AI 从描述中解析；时间也可留空由 AI 解析。</el-text>
        </el-form-item>
        <el-form-item label="开始时间">
          <el-date-picker v-model="draftForm.startAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="可留空由 AI 解析" />
        </el-form-item>
        <el-form-item label="结束时间">
          <el-date-picker v-model="draftForm.endAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="可留空由 AI 解析" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="draftLoading" :disabled="confirmLoading" @click="generateDraft">生成草稿</el-button>
        </el-form-item>
      </el-form>

      <el-alert v-if="draftError" :title="draftError" type="error" :closable="false" show-icon />
      <div v-if="draftResult" class="result">
        <el-tag size="small" :type="draftResult.status === 'PENDING' ? 'success' : 'warning'">
          {{ STATUS_LABEL[draftResult.status] || draftResult.status }}
        </el-tag>
        <el-tag v-if="draftResult.draftId" size="small" type="info" class="meta-tag">草稿 ID：{{ draftResult.draftId }}</el-tag>
        <el-tag v-if="draftResult.expiresAt" size="small" type="info" class="meta-tag">
          有效期至：{{ draftResult.expiresAt.slice(0, 16).replace('T', ' ') }}
        </el-tag>
        <span v-if="draftResult.roomType" class="meta-tag">
          房间类型：{{ draftResult.roomType === 'STUDY' ? '自习间' : '活动室' }}
        </span>
        <div v-if="draftResult.status === 'NEEDS_INFO'" class="answer">
          还缺少：{{ (draftResult.missingFields || []).map((f) => MISSING_LABEL[f] || f).join('、') }}，请补充后重新生成。
        </div>
        <template v-if="draftResult.status === 'PENDING' && draftResult.draftId">
          <el-divider />
          <el-form label-width="100px">
            <el-form-item label="候选房间">
              <el-select v-model="confirmForm.roomId" placeholder="请选择房间" style="width: 320px">
                <el-option v-for="item in draftResult.candidates || []" :key="item.roomId"
                  :label="`${item.buildingName || ''} · ${item.roomName}（${item.roomCode}，${item.capacity}人）`"
                  :value="item.roomId" />
              </el-select>
              <el-text v-if="(draftResult.candidates || []).length === 0" type="warning" size="small" class="tip">
                当前没有可用候选房间，可调整时间后重新生成草稿。
              </el-text>
            </el-form-item>
            <el-form-item label="预约时间">
              <el-date-picker v-model="confirmForm.startAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss"
                placeholder="开始时间" style="width: 210px" />
              <span class="meta-tag">至</span>
              <el-date-picker v-model="confirmForm.endAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss"
                placeholder="结束时间" style="width: 210px" />
            </el-form-item>
            <template v-if="isActivityDraft">
              <el-form-item label="社团名称">
                <el-input v-model="confirmForm.groupName" maxlength="100" />
              </el-form-item>
              <el-form-item label="活动名称">
                <el-input v-model="confirmForm.eventName" maxlength="120" />
              </el-form-item>
              <el-form-item label="预计人数">
                <el-input-number v-model="confirmForm.expectedPeople" :min="1" :max="selectedRoom?.capacity || 500" />
              </el-form-item>
            </template>
            <el-form-item>
              <el-button type="success" :loading="confirmLoading" @click="submitDraft">确认提交</el-button>
              <el-text type="info" size="small" class="tip">自习间将直接生成预约；活动室将生成待审核申请。确认时仍会按原规则校验。</el-text>
            </el-form-item>
          </el-form>
          <div v-if="confirmResult" class="answer">
            已确认：{{ confirmResult.resultType === 'RESERVATION' ? '预约' : '活动室申请' }}
            ID {{ confirmResult.resultId }}，状态 {{ confirmResult.status }}。
          </div>
        </template>
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.block { margin-bottom: 16px; }
.send-btn { margin-left: 12px; }
.meta-tag { margin-left: 8px; }
.tip { margin-left: 8px; }
.result { margin-top: 12px; }
.result-page-note { margin-top: 10px; }
.answer { margin-top: 10px; white-space: pre-wrap; line-height: 1.7; color: #303133; }
.items { margin-top: 10px; }
.json { margin: 0; font-size: 12px; line-height: 1.5; white-space: pre-wrap; word-break: break-all; }
</style>

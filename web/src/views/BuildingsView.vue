<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { listBuildings, type BuildingItem } from '@/api/user'
import { createBuilding } from '@/api/space'
import { ApiError } from '@/api/http'

const loading = ref(false)
const buildings = ref<BuildingItem[]>([])
const total = ref(0)
const visible = ref(false)
const saving = ref(false)
const form = reactive({ buildingCode: '', buildingName: '' })

async function load() {
  loading.value = true
  try {
    const data = await listBuildings({ page: 1, pageSize: 100 })
    buildings.value = data.rows
    total.value = data.total
  } catch (error) {
    ElMessage.error(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

function openCreate() {
  form.buildingCode = ''
  form.buildingName = ''
  visible.value = true
}

async function submit() {
  if (!form.buildingCode.trim() || !form.buildingName.trim()) {
    ElMessage.warning('请填写楼栋编号与名称')
    return
  }
  saving.value = true
  try {
    await createBuilding({ buildingCode: form.buildingCode.trim(), buildingName: form.buildingName.trim() })
    ElMessage.success('楼栋已新建')
    visible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error instanceof ApiError ? error.message : '操作失败')
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-button type="primary" @click="openCreate">新建楼栋</el-button>
    </div>
    <el-table :data="buildings" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="code" label="编号" min-width="140" />
      <el-table-column prop="name" label="名称" min-width="180" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 'ENABLED' ? 'success' : 'info'" size="small">
            {{ row.status === 'ENABLED' ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
    </el-table>
    <div class="total">共 {{ total }} 条</div>

    <el-dialog v-model="visible" title="新建楼栋" width="460px">
      <el-form label-width="90px">
        <el-form-item label="编号" required>
          <el-input v-model="form.buildingCode" maxlength="32" placeholder="如 B-1" />
        </el-form-item>
        <el-form-item label="名称" required>
          <el-input v-model="form.buildingName" maxlength="100" placeholder="如 第一教学楼" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">创建</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<style scoped>
.toolbar { margin-bottom: 16px; }
.total { margin-top: 12px; text-align: right; color: #909399; font-size: 13px; }
</style>

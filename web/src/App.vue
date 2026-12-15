<script setup lang="ts">
import { RouterView } from 'vue-router'
</script>

<template>
  <el-container class="app-shell">
    <el-header class="app-header">
      <div class="app-title">校园空间预约与门禁管理系统</div>
      <div class="app-subtitle">第五阶段基础工程 · 连接自检</div>
    </el-header>
    <el-main>
      <RouterView />
    </el-main>
  </el-container>
</template>

<style>
body {
  margin: 0;
  font-family: 'Microsoft YaHei', 'PingFang SC', Arial, sans-serif;
  background: #f5f7fa;
}
.app-header {
  display: flex;
  align-items: baseline;
  gap: 12px;
  background: #ffffff;
  border-bottom: 1px solid #e4e7ed;
}
.app-title {
  font-size: 18px;
  font-weight: 600;
  color: #303133;
}
.app-subtitle {
  font-size: 13px;
  color: #909399;
}
</style>

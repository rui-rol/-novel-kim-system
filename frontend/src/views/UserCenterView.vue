<script setup>
import { onMounted } from 'vue'
import AppShell from '../components/AppShell.vue'
import { userInfoApi } from '../api/user'
import { useAuthStore } from '../store/auth'

const auth = useAuthStore()

const load = async () => {
  auth.setUser(await userInfoApi())
}

onMounted(load)
</script>

<template>
  <app-shell>
    <el-card>
      <template #header>个人中心</template>
      <el-descriptions v-if="auth.user" :column="1" border>
        <el-descriptions-item label="用户ID">{{ auth.user.id }}</el-descriptions-item>
        <el-descriptions-item label="用户名">{{ auth.user.username }}</el-descriptions-item>
        <el-descriptions-item label="昵称">{{ auth.user.nickname }}</el-descriptions-item>
      </el-descriptions>
    </el-card>
  </app-shell>
</template>

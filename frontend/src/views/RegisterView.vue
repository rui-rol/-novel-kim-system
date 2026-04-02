<script setup>
import { reactive } from 'vue'
import { useRouter } from 'vue-router'
import { registerApi } from '../api/user'
import { ElMessage } from 'element-plus'

const router = useRouter()
const form = reactive({ username: '', password: '', nickname: '' })

const submit = async () => {
  await registerApi(form)
  ElMessage.success('注册成功，请登录')
  router.push('/login')
}
</script>

<template>
  <div class="auth-wrap">
    <el-card class="auth-card">
      <h2>注册</h2>
      <el-form :model="form" label-width="80px">
        <el-form-item label="用户名"><el-input v-model="form.username" /></el-form-item>
        <el-form-item label="昵称"><el-input v-model="form.nickname" /></el-form-item>
        <el-form-item label="密码"><el-input v-model="form.password" type="password" show-password /></el-form-item>
        <el-button type="primary" @click="submit">注册</el-button>
        <el-button @click="router.push('/login')">返回登录</el-button>
      </el-form>
    </el-card>
  </div>
</template>

<style scoped>
.auth-wrap { display: grid; place-items: center; min-height: 100vh; background: linear-gradient(120deg, #dbeafe, #fef3c7); }
.auth-card { width: 420px; }
</style>

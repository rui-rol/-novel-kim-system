<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import AppShell from '../components/AppShell.vue'
import { conceiveGenerateApi } from '../api/conceive'

const router = useRouter()
const loading = ref(false)
const form = reactive({
  theme: '赛博悬疑',
  content: '主角在追查父亲失踪真相时，发现整座城市被记忆篡改技术操控。',
  style: '暗黑现实主义',
  endingType: '开放式反转'
})

const submit = async () => {
  loading.value = true
  try {
    const res = await conceiveGenerateApi(form)
    router.push(`/conceive/result/${res.conceiveId}`)
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <app-shell>
    <el-card>
      <template #header>一键生成小说构思</template>
      <el-form :model="form" label-width="100px">
        <el-form-item label="题材"><el-input v-model="form.theme" /></el-form-item>
        <el-form-item label="梗概"><el-input v-model="form.content" type="textarea" :rows="4" /></el-form-item>
        <el-form-item label="风格"><el-input v-model="form.style" /></el-form-item>
        <el-form-item label="结局"><el-input v-model="form.endingType" /></el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="loading" @click="submit">生成构思</el-button>
          <el-button @click="router.push('/conceive/history')">查看历史</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </app-shell>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppShell from '../components/AppShell.vue'
import { chapterListApi, chapterSaveApi } from '../api/chapter'
import { aiWriteContinueApi, aiWritePolishApi } from '../api/ai'
import { ElMessage } from 'element-plus'

const route = useRoute()
const router = useRouter()
const cid = Number(route.params.cid)
const chid = route.params.chid ? Number(route.params.chid) : null

const form = reactive({
  id: chid,
  conceiveId: cid,
  chapterTitle: '',
  chapterContent: '',
  sort: 1
})
const aiLoading = ref(false)

const load = async () => {
  if (!chid) return
  const list = await chapterListApi(cid)
  const current = list.find((x) => x.id === chid)
  if (current) Object.assign(form, current)
}

const save = async () => {
  await chapterSaveApi(form)
  ElMessage.success('章节已保存')
  router.push(`/chapter/list/${cid}`)
}

// AI 续写：在当前内容末尾追加生成文本。
const aiContinue = async () => {
  aiLoading.value = true
  try {
    const data = await aiWriteContinueApi({ conceiveId: cid, text: form.chapterContent, instruction: '续写约200字，推进冲突' })
    const text = data?.result?.result || data?.result?.raw || JSON.stringify(data.result)
    form.chapterContent = `${form.chapterContent}\n\n${text}`
  } finally {
    aiLoading.value = false
  }
}

// AI 润色：保持剧情不变，优化表达风格。
const aiPolish = async () => {
  aiLoading.value = true
  try {
    const data = await aiWritePolishApi({ conceiveId: cid, text: form.chapterContent, instruction: '提升文风与节奏，保持剧情不变' })
    form.chapterContent = data?.result?.result || data?.result?.raw || JSON.stringify(data.result)
  } finally {
    aiLoading.value = false
  }
}

onMounted(load)
</script>

<template>
  <app-shell>
    <el-card>
      <template #header>章节编辑器（富文本/Markdown简版）</template>
      <el-form :model="form" label-width="90px">
        <el-form-item label="章节标题"><el-input v-model="form.chapterTitle" /></el-form-item>
        <el-form-item label="排序"><el-input-number v-model="form.sort" :min="1" /></el-form-item>
        <el-form-item label="内容">
          <el-input v-model="form.chapterContent" type="textarea" :rows="16" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="save">保存章节</el-button>
          <el-button :loading="aiLoading" @click="aiContinue">AI续写</el-button>
          <el-button :loading="aiLoading" @click="aiPolish">AI润色</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </app-shell>
</template>

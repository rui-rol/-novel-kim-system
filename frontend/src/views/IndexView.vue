<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import AppShell from '../components/AppShell.vue'
import { conceiveGenerateApi } from '../api/conceive'

const router = useRouter()
const loading = ref(false)

// 预置可选项：支持下拉直选，也支持用户自由输入。
const themeOptions = [
  '赛博悬疑', '都市异能', '仙侠成长', '末日求生', '无限流',
  '历史权谋', '校园青春', '克苏鲁惊悚', '轻喜恋爱', '现实主义'
]

const styleOptions = [
  '暗黑现实主义', '热血成长', '轻松幽默', '诗意抒情', '硬核科幻',
  '悬疑烧脑', '治愈温暖', '群像史诗', '电影化叙事', '克制冷峻'
]

const endingOptions = [
  '开放式反转', '圆满收束', '悲剧落幕', '悬念续作', '黑色幽默式结尾',
  '因果闭环', '主角牺牲', 'HE（圆满）', 'BE（遗憾）', '双结局分支'
]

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
        <el-form-item label="题材">
          <el-select
            v-model="form.theme"
            filterable
            allow-create
            default-first-option
            clearable
            placeholder="可选择或自定义题材"
            style="width: 100%"
          >
            <el-option v-for="item in themeOptions" :key="item" :label="item" :value="item" />
          </el-select>
        </el-form-item>

        <el-form-item label="梗概">
          <el-input v-model="form.content" type="textarea" :rows="4" />
        </el-form-item>

        <el-form-item label="风格">
          <el-select
            v-model="form.style"
            filterable
            allow-create
            default-first-option
            clearable
            placeholder="可选择或自定义风格"
            style="width: 100%"
          >
            <el-option v-for="item in styleOptions" :key="item" :label="item" :value="item" />
          </el-select>
        </el-form-item>

        <el-form-item label="结局">
          <el-select
            v-model="form.endingType"
            filterable
            allow-create
            default-first-option
            clearable
            placeholder="可选择或自定义结局"
            style="width: 100%"
          >
            <el-option v-for="item in endingOptions" :key="item" :label="item" :value="item" />
          </el-select>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="loading" @click="submit">生成构思</el-button>
          <el-button @click="router.push('/conceive/history')">查看历史</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </app-shell>
</template>

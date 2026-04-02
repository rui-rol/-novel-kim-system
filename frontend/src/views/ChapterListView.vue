<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppShell from '../components/AppShell.vue'
import { chapterListApi, characterStatusApi } from '../api/chapter'

const route = useRoute()
const router = useRouter()
const cid = Number(route.params.id)
const chapters = ref([])
const characters = ref([])

const load = async () => {
  chapters.value = await chapterListApi(cid)
  characters.value = await characterStatusApi(cid)
}

onMounted(load)
</script>

<template>
  <app-shell>
    <el-row :gutter="16">
      <el-col :span="16">
        <el-card>
          <template #header>
            <div style="display:flex;justify-content:space-between;align-items:center">
              <span>章节管理</span>
              <el-button type="primary" @click="router.push(`/chapter/editor/${cid}`)">新建章节</el-button>
            </div>
          </template>
          <el-table :data="chapters" border>
            <el-table-column prop="sort" label="排序" width="80" />
            <el-table-column prop="chapterTitle" label="标题" />
            <el-table-column prop="updateTime" label="更新时间" width="180" />
            <el-table-column label="操作" width="160">
              <template #default="{ row }">
                <el-button type="primary" link @click="router.push(`/chapter/editor/${cid}/${row.id}`)">编辑</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card>
          <template #header>人物状态追踪</template>
          <el-empty v-if="!characters.length" description="暂无人物状态" />
          <el-timeline v-else>
            <el-timeline-item v-for="(item, i) in characters" :key="i" :timestamp="item.updateTime">
              <div><b>{{ item.characterName }}</b>（{{ item.mood || '未知情绪' }}）</div>
              <div>好感度：{{ item.favorability ?? '-' }}</div>
              <div>{{ item.situation }}</div>
            </el-timeline-item>
          </el-timeline>
        </el-card>
      </el-col>
    </el-row>
  </app-shell>
</template>

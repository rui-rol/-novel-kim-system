<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import AppShell from '../components/AppShell.vue'
import { conceiveHistoryApi } from '../api/conceive'

const router = useRouter()
const list = ref([])

const load = async () => {
  list.value = await conceiveHistoryApi()
}

onMounted(load)
</script>

<template>
  <app-shell>
    <el-card>
      <template #header>构思历史</template>
      <el-table :data="list" border>
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="theme" label="题材" />
        <el-table-column prop="style" label="风格" width="140" />
        <el-table-column prop="endingType" label="结局" width="140" />
        <el-table-column prop="updateVersion" label="版本" width="80" />
        <el-table-column prop="updateTime" label="更新时间" width="180" />
        <el-table-column label="操作" width="260">
          <template #default="{ row }">
            <el-button type="primary" link @click="router.push(`/conceive/result/${row.id}`)">查看</el-button>
            <el-button type="success" link @click="router.push(`/chapter/list/${row.id}`)">章节</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </app-shell>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import AppShell from '../components/AppShell.vue'
import { conceiveDeleteApi, conceiveHistoryApi } from '../api/conceive'

const router = useRouter()
const list = ref([])
const loading = ref(false)

const load = async () => {
  loading.value = true
  try {
    list.value = await conceiveHistoryApi()
  } finally {
    loading.value = false
  }
}

const remove = async (id) => {
  await conceiveDeleteApi(id)
  ElMessage.success('构思已删除')
  await load()
}

onMounted(load)
</script>

<template>
  <app-shell>
    <el-card>
      <template #header>构思历史</template>
      <el-table :data="list" border v-loading="loading" empty-text="暂无构思记录，去生成一个吧~">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="theme" label="题材" min-width="140" />
        <el-table-column prop="style" label="风格" width="140" />
        <el-table-column prop="endingType" label="结局" width="140" />
        <el-table-column prop="updateVersion" label="版本" width="80" />
        <el-table-column prop="updateTime" label="更新时间" width="180" />
        <el-table-column label="操作" width="300" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="router.push(`/conceive/result/${row.id}`)">查看</el-button>
            <el-button type="success" link @click="router.push(`/chapter/list/${row.id}`)">章节</el-button>
            <el-popconfirm title="确定删除这条构思及其章节/微调记录吗？" @confirm="remove(row.id)">
              <template #reference>
                <el-button type="danger" link>删除</el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </app-shell>
</template>

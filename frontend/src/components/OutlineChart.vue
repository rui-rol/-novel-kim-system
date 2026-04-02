<script setup>
import { computed } from 'vue'
import VChart from 'vue-echarts'

const props = defineProps({
  outline: { type: Array, default: () => [] }
})

const option = computed(() => ({
  tooltip: { trigger: 'item' },
  series: [{
    type: 'tree',
    data: [{
      name: '故事大纲',
      children: props.outline.map((item, index) => ({ name: `${index + 1}. ${item}` }))
    }],
    top: '5%',
    left: '10%',
    bottom: '5%',
    right: '20%',
    symbolSize: 10,
    label: { position: 'left', verticalAlign: 'middle', align: 'right' },
    leaves: { label: { position: 'right', align: 'left' } },
    expandAndCollapse: true,
    initialTreeDepth: -1,
    animationDuration: 550
  }]
}))
</script>

<template>
  <v-chart :option="option" style="height: 420px" autoresize />
</template>

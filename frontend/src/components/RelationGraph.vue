<script setup>
import { onMounted, onBeforeUnmount, ref, watch } from 'vue'
import G6 from '@antv/g6'

const props = defineProps({
  relations: { type: Array, default: () => [] }
})

const containerRef = ref(null)
let graph = null

const buildData = () => {
  const nodeSet = new Set()
  const nodes = []
  const edges = []
  props.relations.forEach((item) => {
    if (!nodeSet.has(item.source)) {
      nodeSet.add(item.source)
      nodes.push({ id: item.source, label: item.source })
    }
    if (!nodeSet.has(item.target)) {
      nodeSet.add(item.target)
      nodes.push({ id: item.target, label: item.target })
    }
    edges.push({ source: item.source, target: item.target, label: item.label || '' })
  })
  return { nodes, edges }
}

const renderGraph = () => {
  if (!containerRef.value) return
  if (graph) {
    graph.destroy()
  }

  graph = new G6.Graph({
    container: containerRef.value,
    width: containerRef.value.clientWidth,
    height: 380,
    layout: { type: 'force', preventOverlap: true, linkDistance: 180 },
    defaultNode: {
      size: 46,
      style: { fill: '#fde68a', stroke: '#f59e0b', lineWidth: 2 },
      labelCfg: { style: { fill: '#111827', fontSize: 12 } }
    },
    defaultEdge: {
      type: 'line',
      style: { stroke: '#6b7280', endArrow: true },
      labelCfg: { autoRotate: true, style: { fill: '#374151' } }
    },
    modes: { default: ['drag-canvas', 'zoom-canvas', 'drag-node'] }
  })

  graph.data(buildData())
  graph.render()
}

watch(() => props.relations, renderGraph, { deep: true })

onMounted(renderGraph)
onBeforeUnmount(() => graph?.destroy())
</script>

<template>
  <div ref="containerRef" class="graph"></div>
</template>

<style scoped>
.graph {
  width: 100%;
  min-height: 380px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #fff;
}
</style>

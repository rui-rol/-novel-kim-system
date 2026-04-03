<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import G6 from '@antv/g6'

const props = defineProps({
  relations: { type: Array, default: () => [] }
})

const mode = ref('mindmap')
const containerRef = ref(null)
let graph = null

const graphData = computed(() => {
  const validRelations = (props.relations || []).filter((item) => item?.source && item?.target)

  const nodeSet = new Set()
  const nodes = []
  const edges = []
  validRelations.forEach((item) => {
    if (!nodeSet.has(item.source)) {
      nodeSet.add(item.source)
      nodes.push({ id: item.source, label: item.source })
    }
    if (!nodeSet.has(item.target)) {
      nodeSet.add(item.target)
      nodes.push({ id: item.target, label: item.target })
    }
    edges.push({ source: item.source, target: item.target, label: item.label || '关联' })
  })

  const degree = new Map()
  edges.forEach((edge) => {
    degree.set(edge.source, (degree.get(edge.source) || 0) + 1)
    degree.set(edge.target, (degree.get(edge.target) || 0) + 1)
  })

  let rootId = ''
  let best = -1
  degree.forEach((v, k) => {
    if (v > best) {
      best = v
      rootId = k
    }
  })
  if (!rootId && nodes[0]) rootId = nodes[0].id

  const adjacency = new Map()
  edges.forEach((edge) => {
    if (!adjacency.has(edge.source)) adjacency.set(edge.source, [])
    if (!adjacency.has(edge.target)) adjacency.set(edge.target, [])
    adjacency.get(edge.source).push({ id: edge.target, label: edge.label })
    adjacency.get(edge.target).push({ id: edge.source, label: edge.label })
  })

  const visited = new Set()
  const buildTree = (id, incomingLabel = '') => {
    visited.add(id)
    const children = []
    const neighbors = adjacency.get(id) || []
    for (const neighbor of neighbors) {
      if (visited.has(neighbor.id)) continue
      children.push(buildTree(neighbor.id, neighbor.label || '关联'))
    }
    return {
      id,
      label: incomingLabel ? `${id}\n${incomingLabel}` : id,
      children
    }
  }

  let tree = null
  if (rootId) {
    tree = buildTree(rootId)
    const remain = nodes.filter((node) => !visited.has(node.id)).map((node) => ({ id: node.id, label: `${node.id}\n支线`, children: [] }))
    if (remain.length) {
      tree.children = [...(tree.children || []), ...remain]
    }
  }

  return {
    graph: { nodes, edges },
    tree
  }
})

const destroyGraph = () => {
  graph?.destroy()
  graph = null
}

const renderMindMap = () => {
  if (!containerRef.value || !graphData.value.tree) return

  graph = new G6.TreeGraph({
    container: containerRef.value,
    width: containerRef.value.clientWidth,
    height: 420,
    fitView: true,
    fitViewPadding: [24, 24, 24, 24],
    animate: true,
    layout: {
      type: 'compactBox',
      direction: 'LR',
      getId: (d) => d.id,
      getHeight: () => 32,
      getWidth: () => 120,
      getVGap: () => 16,
      getHGap: () => 50
    },
    defaultNode: {
      type: 'rect',
      size: [128, 42],
      style: {
        fill: '#eef2ff',
        stroke: '#4f46e5',
        radius: 8,
        lineWidth: 1.5
      },
      labelCfg: {
        style: { fill: '#1f2937', fontSize: 12, lineHeight: 16 }
      }
    },
    defaultEdge: {
      type: 'cubic-horizontal',
      style: { stroke: '#94a3b8', lineWidth: 1.5 }
    },
    modes: { default: ['drag-canvas', 'zoom-canvas'] }
  })

  graph.data(graphData.value.tree)
  graph.render()
  graph.fitView()
}

const renderNetwork = () => {
  if (!containerRef.value) return
  graph = new G6.Graph({
    container: containerRef.value,
    width: containerRef.value.clientWidth,
    height: 420,
    layout: { type: 'force', preventOverlap: true, linkDistance: 170 },
    defaultNode: {
      size: 44,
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

  graph.data(graphData.value.graph)
  graph.render()
}

const renderGraph = () => {
  destroyGraph()
  if (!graphData.value.graph.nodes.length) return
  if (mode.value === 'mindmap') {
    renderMindMap()
  } else {
    renderNetwork()
  }
}

const onResize = () => {
  if (!graph || !containerRef.value) return
  graph.changeSize(containerRef.value.clientWidth, 420)
  graph.fitView?.()
}

watch(() => [props.relations, mode.value], renderGraph, { deep: true })

onMounted(() => {
  renderGraph()
  window.addEventListener('resize', onResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  destroyGraph()
})
</script>

<template>
  <div>
    <div class="toolbar">
      <span>关系视图：</span>
      <el-radio-group v-model="mode" size="small">
        <el-radio-button label="mindmap">思维导图</el-radio-button>
        <el-radio-button label="network">关系网络</el-radio-button>
      </el-radio-group>
    </div>
    <div v-if="!graphData.graph.nodes.length" class="empty">暂无关系数据</div>
    <div v-else ref="containerRef" class="graph"></div>
  </div>
</template>

<style scoped>
.toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}
.graph {
  width: 100%;
  min-height: 420px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #fff;
}
.empty {
  min-height: 220px;
  border: 1px dashed #cbd5e1;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #64748b;
  background: #f8fafc;
}
</style>

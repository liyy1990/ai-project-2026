<template>
  <div class="hot-word-page">
    <!-- 图表区域 -->
    <el-row :gutter="20" class="chart-row">
      <el-col :span="12">
        <el-card shadow="hover" class="chart-card">
          <template #header>
            <div class="card-header">
              <span>词云图</span>
              <el-button type="danger" :icon="Delete" @click="handleClean" :loading="cleaning">
                清空数据
              </el-button>
            </div>
          </template>
          <div ref="wordCloudRef" class="chart-container" v-loading="loading"></div>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="hover" class="chart-card">
          <template #header>
            <div class="card-header">
              <span>热词TOP10</span>
            </div>
          </template>
          <div ref="barChartRef" class="chart-container" v-loading="loading"></div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 列表区域 -->
    <el-card shadow="hover" class="table-card">
      <template #header>
        <div class="card-header">
          <span>热词列表</span>
          <div class="header-actions">
            <el-input
              v-model="searchWord"
              placeholder="搜索热词"
              :prefix-icon="Search"
              clearable
              style="width: 200px"
              @input="handleSearch"
            />
            <el-button type="primary" :icon="Refresh" @click="loadData">刷新</el-button>
          </div>
        </div>
      </template>

      <el-table
        :data="pagedData"
        v-loading="loading"
        border
        stripe
        style="width: 100%"
      >
        <el-table-column type="index" label="序号" width="70" align="center" />
        <el-table-column prop="word" label="热词" min-width="180" show-overflow-tooltip />
        <el-table-column prop="countNum" label="出现频次" width="120" align="center" sortable>
          <template #default="{ row }">
            <el-tag type="danger" effect="plain">{{ row.countNum }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="businessType" label="业务类型" width="150" align="center">
          <template #default="{ row }">
            <el-tag :type="getBusinessTagType(row.businessType)" size="small">
              {{ row.businessType || '-' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="占比" width="200" align="center">
          <template #default="{ row }">
            <el-progress
              :percentage="getPercentage(row.countNum)"
              :color="getProgressColor(row.countNum)"
              :stroke-width="14"
              :text-inside="true"
            />
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrapper">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="filteredData.length"
          layout="total, sizes, prev, pager, next, jumper"
          background
        />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount, watch, nextTick } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Search, Refresh } from '@element-plus/icons-vue'
import * as echarts from 'echarts'
import 'echarts-wordcloud'
import { getHotWordList, cleanHotWord } from '@/api/hotWord'

const loading = ref(false)
const cleaning = ref(false)
const dataList = ref([])
const searchWord = ref('')
const currentPage = ref(1)
const pageSize = ref(10)

const wordCloudRef = ref(null)
const barChartRef = ref(null)
let wordCloudChart = null
let barChart = null

const filteredData = computed(() => {
  if (!searchWord.value) return dataList.value
  return dataList.value.filter(item =>
    item.word?.toLowerCase().includes(searchWord.value.toLowerCase())
  )
})

const pagedData = computed(() => {
  const start = (currentPage.value - 1) * pageSize.value
  return filteredData.value.slice(start, start + pageSize.value)
})

const top10Data = computed(() => {
  return [...dataList.value]
    .sort((a, b) => (b.countNum || 0) - (a.countNum || 0))
    .slice(0, 10)
})

const maxCount = computed(() => {
  if (dataList.value.length === 0) return 1
  return Math.max(...dataList.value.map(d => d.countNum || 0), 1)
})

function getPercentage(countNum) {
  return Math.round(((countNum || 0) / maxCount.value) * 100)
}

function getProgressColor(countNum) {
  const pct = getPercentage(countNum)
  if (pct >= 70) return '#f56c6c'
  if (pct >= 40) return '#e6a23c'
  return '#409eff'
}

function getBusinessTagType(type) {
  const typeMap = {
    'chat': '',
    'search': 'success',
    'upload': 'warning',
    'default': 'info'
  }
  return typeMap[type] || 'info'
}

function handleSearch() {
  currentPage.value = 1
}

async function loadData() {
  loading.value = true
  try {
    const res = await getHotWordList()
    const list = Array.isArray(res) ? res : (res.data || [])
    dataList.value = list || []
    await nextTick()
    renderWordCloud()
    renderBarChart()
    if (list && list.length > 0) {
      ElMessage.success(`加载成功，共 ${list.length} 条数据`)
    } else {
      ElMessage.info('暂无热词数据')
    }
  } catch (error) {
    console.error('加载热词数据失败:', error)
    ElMessage.error('加载热词数据失败')
  } finally {
    loading.value = false
  }
}

function renderWordCloud() {
  if (!wordCloudRef.value) return
  if (!wordCloudChart) {
    wordCloudChart = echarts.init(wordCloudRef.value)
  }

  const chartData = dataList.value.map(item => ({
    name: item.word || '未知',
    value: item.countNum || 0
  }))

  wordCloudChart.setOption({
    tooltip: {
      show: true,
      formatter: (params) => `${params.name}: ${params.value}次`
    },
    series: [
      {
        type: 'wordCloud',
        shape: 'circle',
        left: 'center',
        top: 'center',
        width: '90%',
        height: '90%',
        sizeRange: [14, 60],
        rotationRange: [-45, 45],
        rotationStep: 15,
        gridSize: 8,
        drawOutOfBound: false,
        textStyle: {
          fontFamily: 'sans-serif',
          fontWeight: 'bold',
          color: function () {
            const colors = [
              '#1e95ff', '#00d4ff', '#5e72e4', '#11cdef',
              '#2dce89', '#f5365c', '#fb6340', '#ffd600',
              '#8965e0', '#5257f2'
            ]
            return colors[Math.floor(Math.random() * colors.length)]
          }
        },
        emphasis: {
          textStyle: {
            shadowBlur: 10,
            shadowColor: 'rgba(0, 0, 0, 0.3)'
          }
        },
        data: chartData
      }
    ]
  })
}

function renderBarChart() {
  if (!barChartRef.value) return
  if (!barChart) {
    barChart = echarts.init(barChartRef.value)
  }

  const sorted = top10Data.value
  const words = sorted.map(d => d.word || '未知')
  const counts = sorted.map(d => d.countNum || 0)

  barChart.setOption({
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      formatter: (params) => {
        const p = params[0]
        return `${p.name}<br/>频次: <b>${p.value}</b>次`
      }
    },
    grid: {
      left: '3%',
      right: '6%',
      bottom: '3%',
      top: '3%',
      containLabel: true
    },
    xAxis: {
      type: 'value',
      axisLabel: { color: '#606266' },
      splitLine: { lineStyle: { type: 'dashed', color: '#e8e8e8' } }
    },
    yAxis: {
      type: 'category',
      data: words.reverse(),
      axisLabel: {
        color: '#303133',
        fontSize: 12,
        formatter: (val) => val.length > 8 ? val.slice(0, 8) + '...' : val
      },
      axisTick: { show: false },
      axisLine: { lineStyle: { color: '#dcdfe6' } }
    },
    series: [
      {
        type: 'bar',
        data: counts.reverse(),
        barWidth: '60%',
        itemStyle: {
          borderRadius: [0, 6, 6, 0],
          color: new echarts.graphic.LinearGradient(0, 0, 1, 0, [
            { offset: 0, color: '#1e95ff' },
            { offset: 1, color: '#00d4ff' }
          ])
        },
        label: {
          show: true,
          position: 'right',
          color: '#606266',
          fontSize: 12,
          formatter: '{c}'
        }
      }
    ]
  })
}

async function handleClean() {
  try {
    await ElMessageBox.confirm('确定要清空所有热词数据吗？此操作不可恢复！', '危险操作', {
      confirmButtonText: '确定清空',
      cancelButtonText: '取消',
      type: 'error',
      confirmButtonClass: 'el-button--danger'
    })
    cleaning.value = true
    await cleanHotWord()
    ElMessage.success('清空成功')
    dataList.value = []
    await nextTick()
    renderWordCloud()
    renderBarChart()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('清空失败')
    }
  } finally {
    cleaning.value = false
  }
}

function handleResize() {
  wordCloudChart?.resize()
  barChart?.resize()
}

onMounted(() => {
  loadData()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  wordCloudChart?.dispose()
  barChart?.dispose()
})

watch(() => dataList.value, () => {
  nextTick(() => {
    renderWordCloud()
    renderBarChart()
  })
}, { deep: true })
</script>

<style scoped>
.hot-word-page {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.chart-row {
  margin-bottom: 0;
}

.chart-card {
  border-radius: 8px;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 16px;
  font-weight: 600;
  color: #303133;
}

.header-actions {
  display: flex;
  gap: 12px;
  align-items: center;
}

.chart-container {
  height: 400px;
  width: 100%;
}

.table-card {
  border-radius: 8px;
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

:deep(.el-card__header) {
  padding: 14px 20px;
  border-bottom: 1px solid #ebeef5;
}

:deep(.el-card__body) {
  padding: 20px;
}
</style>

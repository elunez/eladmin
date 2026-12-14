<template>
  <el-tabs v-model="activeName" style="padding: 8px 20px 16px;" @tab-click="tabClick">
    <el-tab-pane label="本地存储" name="first">
      <Local ref="local" />
    </el-tab-pane>
    <el-tab-pane label="对象存储" name="second">
      <S3 ref="s3" />
    </el-tab-pane>
  </el-tabs>
</template>

<script>
import S3 from './s3/index'
import Local from './local/index'
export default {
  name: 'Storage',
  components: { S3, Local },
  data() {
    return {
      activeName: 'first'
    }
  },
  methods: {
    tabClick(tab) {
      const name = (tab && (tab.paneName || tab.name)) || this.activeName
      if (name === 'first') {
        this.$refs.local && this.$refs.local.crud.toQuery()
      } else {
        this.$refs.s3 && this.$refs.s3.crud.toQuery()
      }
    }
  }
}
</script>

<style scoped>
/* 表格已有底边线，隐藏右侧固定列单独绘制的底边线。 */
.el-tabs :deep(.el-table__fixed-right::before) {
  display: none;
}
</style>

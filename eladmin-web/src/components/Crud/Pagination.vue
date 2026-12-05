<!--分页-->
<template>
  <div class="pagination-wrapper">
    <el-pagination
      background
      :page-size.sync="page.size"
      :total="page.total"
      :current-page.sync="page.page"
      layout="total, sizes, prev, pager, next, jumper"
      @size-change="crud.sizeChangeHandler($event)"
      @current-change="crud.pageChangeHandler"
    />
  </div>
</template>
<script>
import { pagination } from '@crud/crud'
export default {
  mixins: [pagination()]
}
</script>
<style lang="scss" scoped>
.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  padding: 16px 0 4px;
}
</style>

<#function fieldLabel column>
  <#return column.remark?has_content?then(column.remark, column.changeColumnName)>
</#function>
<#assign hasBetween = betweens?? && (betweens?size > 0)>
<#assign ruleColumns = []>
<#if columns??>
  <#list columns as column>
    <#if column.formShow && column.istNotNull>
      <#assign ruleColumns = ruleColumns + [column]>
    </#if>
  </#list>
</#if>
<#--noinspection ALL-->
<template>
  <div class="app-container">
    <!--工具栏-->
    <div class="head-container">
    <#if hasQuery>
      <div v-if="crud.props.searchToggle">
        <!-- 搜索 -->
        <#if queryColumns??>
          <#list queryColumns as column>
            <#if column.queryType != 'BetWeen'>
        <label v-pre class="el-form-item-label">${fieldLabel(column)?html}</label>
              <#if (column.dictName)?? && (column.dictName) != "">
        <el-select v-model="query.${column.changeColumnName}" clearable filterable :placeholder="'请选择${fieldLabel(column)?js_string?html}'" class="filter-item" style="width: 185px;" @change="crud.toQuery">
          <el-option
            v-for="item in dict['${column.dictName?js_string?html}']"
            :key="item.id"
            :label="item.label"
            :value="item.value" />
        </el-select>
              <#else>
        <el-input v-model="query.${column.changeColumnName}" clearable :placeholder="'${fieldLabel(column)?js_string?html}'" style="width: 185px;" class="filter-item" @keyup.enter="crud.toQuery" />
              </#if>
            </#if>
          </#list>
        </#if>
        <#if hasBetween>
          <#list betweens as column>
        <date-range-picker
          v-model="query.${column.changeColumnName}"
          :start-placeholder="'${fieldLabel(column)?js_string?html}开始'"
          :end-placeholder="'${fieldLabel(column)?js_string?html}结束'"
          class="date-item"
        />
          </#list>
        </#if>
        <rrOperation :crud="crud" />
      </div>
    </#if>
      <!--如果想在工具栏加入更多按钮，可以使用插槽方式， #left 或 #right-->
      <crudOperation :permission="permission" />
      <!--表单组件-->
      <el-dialog :close-on-click-modal="false" :before-close="crud.cancelCU" :model-value="crud.status.cu > 0" :title="crud.status.title" width="520px">
        <el-form ref="form" :model="form"<#if (ruleColumns?size > 0)> :rules="rules"</#if> size="small" label-width="90px">
    <#if columns??>
      <#list columns as column>
        <#if column.formShow>
          <el-form-item :label="'${fieldLabel(column)?js_string?html}'"<#if column.istNotNull> prop="${column.changeColumnName}"</#if>>
            <#if column.formType = 'Input'>
            <el-input v-model="form.${column.changeColumnName}" style="width: 100%;" />
            <#elseif column.formType = 'Textarea'>
            <el-input v-model="form.${column.changeColumnName}" :rows="3" type="textarea" style="width: 100%;" />
            <#elseif column.formType = 'Radio'>
              <#if (column.dictName)?? && (column.dictName) != "">
            <el-radio-group v-model="form.${column.changeColumnName}">
              <el-radio v-for="item in dict['${column.dictName?js_string?html}']" :key="item.id" :value="item.value">{{ item.label }}</el-radio>
            </el-radio-group>
              <#else>
            未设置字典，请手动设置 Radio
              </#if>
            <#elseif column.formType = 'Select'>
              <#if (column.dictName)?? && (column.dictName) != "">
            <el-select v-model="form.${column.changeColumnName}" filterable placeholder="请选择" style="width: 100%;">
              <el-option
                v-for="item in dict['${column.dictName?js_string?html}']"
                :key="item.id"
                :label="item.label"
                :value="item.value" />
            </el-select>
              <#else>
            未设置字典，请手动设置 Select
              </#if>
            <#else>
            <el-date-picker v-model="form.${column.changeColumnName}" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width: 100%;" />
            </#if>
          </el-form-item>
        </#if>
      </#list>
    </#if>
        </el-form>
        <template #footer>
          <div class="dialog-footer">
            <el-button link @click="crud.cancelCU">取消</el-button>
            <el-button :loading="crud.status.cu === 2" type="primary" @click="crud.submitCU">确认</el-button>
          </div>
        </template>
      </el-dialog>
      <!--表格渲染-->
      <el-table ref="table" v-loading="crud.loading" :data="crud.data" size="small" style="width: 100%;" @selection-change="crud.selectionChangeHandler">
        <el-table-column type="selection" width="48" />
        <el-table-column type="index" :index="crud.getRowIndex" label="序号" width="72" />
        <#if columns??>
          <#list columns as column>
            <#if column.columnShow>
              <#if (column.dictName)?? && (column.dictName) != "">
        <el-table-column :show-overflow-tooltip="true" prop="${column.changeColumnName}" :label="'${fieldLabel(column)?js_string?html}'">
          <template #default="scope">
            <span v-text="dict.label['${column.dictName?js_string?html}'][scope.row.${column.changeColumnName}]" />
          </template>
        </el-table-column>
              <#else>
        <el-table-column :show-overflow-tooltip="true" prop="${column.changeColumnName}" :label="'${fieldLabel(column)?js_string?html}'" />
              </#if>
            </#if>
          </#list>
        </#if>
        <el-table-column v-if="checkPer(['${changeClassName}:edit','${changeClassName}:del'])" label="操作" width="150px" align="center" fixed="right">
          <template #default="scope">
            <udOperation
              :data="scope.row"
              :permission="permission"
            />
          </template>
        </el-table-column>
      </el-table>
      <!--分页组件-->
      <pagination />
    </div>
  </div>
</template>

<script>
import crud${className} from '@/api/${changeClassName}'
import CRUD, { presenter, header, form, crud } from '@crud/crud'
import rrOperation from '@crud/RR.operation'
import crudOperation from '@crud/CRUD.operation'
import udOperation from '@crud/UD.operation'
import pagination from '@crud/Pagination'
<#if hasBetween>
import DateRangePicker from '@/components/DateRangePicker'
</#if>

const defaultForm = { <#if columns??><#list columns as column>${column.changeColumnName}: null<#if column_has_next>, </#if></#list></#if> }
export default {
  name: '${className}',
  components: { pagination, crudOperation, rrOperation, udOperation<#if hasBetween>, DateRangePicker</#if> },
  mixins: [presenter(), header(), form(defaultForm), crud()],
  <#if hasDict>
  dicts: [<#list dicts as dict>'${dict?js_string}'<#if dict_has_next>, </#if></#list>],
  </#if>
  cruds() {
    return CRUD({ title: '${apiAlias?js_string}', url: 'api/${changeClassName}', idField: '${pkChangeColName}', sort: '${pkChangeColName},desc', crudMethod: { ...crud${className} }})
  },
  data() {
    return {
      permission: {
        add: ['${changeClassName}:add'],
        edit: ['${changeClassName}:edit'],
        del: ['${changeClassName}:del']
      },
      rules: {
        <#list ruleColumns as column>
        ${column.changeColumnName}: [
          { required: true, message: '${fieldLabel(column)?js_string}不能为空', trigger: '${(column.formType == "Select" || column.formType == "Radio" || column.formType == "Date")?then("change", "blur")}' }
        ]<#if column_has_next>,</#if>
        </#list>
      }
    }
  },
  methods: {
    // 钩子：在获取表格数据之前执行，false 则代表不获取数据
    [CRUD.HOOK.beforeRefresh]() {
      return true
    }
  }
}
</script>

<style scoped>

</style>

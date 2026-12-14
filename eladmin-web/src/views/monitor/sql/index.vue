<template>
  <elFrame :src="sqlApi" />
</template>
<script>
import { useApiStore } from '@/store/modules/api'
import elFrame from '@/components/Iframe/index.vue'
export default {
  name: 'Sql',
  components: { elFrame },
  computed: {
    sqlApi() {
      return useApiStore().sqlApi
    }
  }
}
</script>

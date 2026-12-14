<template>
  <div />
</template>

<script>
export default {
  created() {
    const { params, query } = this.$route
    const { path } = params
    const targetPath = Array.isArray(path) ? path.join('/') : (path || '')
    this.$router.replace({ path: '/' + targetPath, query })
  }
}
</script>

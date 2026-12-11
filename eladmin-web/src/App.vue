<template>
  <div id="app">
    <router-view />
  </div>
</template>

<script>
export default {
  name: 'App',
  watch: {
    '$store.state.settings.title'(siteTitle) {
      const pageTitle = this.$route && this.$route.meta && this.$route.meta.title
      const suffix = siteTitle || 'ELADMIN'
      document.title = pageTitle ? `${pageTitle} - ${suffix}` : suffix
    }
  },
  created() {
    this.$store.dispatch('settings/loadSiteConfig')
  }
}
</script>

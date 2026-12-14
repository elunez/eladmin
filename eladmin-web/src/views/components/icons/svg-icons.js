const modules = import.meta.glob('../../../assets/icons/svg/*.svg')

const svgIcons = Object.keys(modules).map(filePath => {
  const match = filePath.match(/\/([^/]+)\.svg$/)
  return match ? match[1] : ''
}).filter(Boolean).sort()

export default svgIcons

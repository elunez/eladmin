/**
 * 部门/树形选择器工具函数（配合 Element Plus el-tree-select 懒加载与回显）
 */

export function normalizeDeptNodes(nodes) {
  if (!Array.isArray(nodes)) return []
  return nodes.map(item => {
    const copy = {
      ...item,
      label: item.label || item.name || String(item.id)
    }
    if (Array.isArray(item.children) && item.children.length > 0) {
      copy.children = normalizeDeptNodes(item.children)
    } else {
      delete copy.children
    }
    copy.isLeaf = !copy.hasChildren && (!Array.isArray(copy.children) || copy.children.length === 0)
    return copy
  })
}

export function flattenTreeNodes(nodes, result = []) {
  if (!Array.isArray(nodes)) return result
  nodes.forEach(node => {
    if (!node) return
    result.push({
      id: node.id,
      label: node.label || node.name || String(node.id)
    })
    if (Array.isArray(node.children) && node.children.length > 0) {
      flattenTreeNodes(node.children, result)
    }
  })
  return result
}

export function collectExpandedKeys(nodes, keys = []) {
  if (!Array.isArray(nodes)) return keys
  nodes.forEach(node => {
    if (node && Array.isArray(node.children) && node.children.length > 0) {
      keys.push(node.id)
      collectExpandedKeys(node.children, keys)
    }
  })
  return keys
}

export function collectDescendantIds(treeNode) {
  const ids = []
  const walk = node => {
    if (!node || !Array.isArray(node.childNodes)) return
    node.childNodes.forEach(child => {
      if (child && child.data && child.data.id != null) {
        ids.push(child.data.id)
      }
      walk(child)
    })
  }
  walk(treeNode)
  return ids
}

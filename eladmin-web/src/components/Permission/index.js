import permission from './permission'
import role from './role'

const install = function(app) {
  app.directive('permission', permission)
  app.directive('role', role)
}

export default { install }

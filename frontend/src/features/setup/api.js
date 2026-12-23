import { api } from '../../lib/apiClient'

export function createResourceApi(basePath) {
  return {
    list: (params) => api.get(basePath, params),
    get: (id) => api.get(`${basePath}/${id}`),
    create: (body) => api.post(basePath, body),
    update: (id, body) => api.put(`${basePath}/${id}`, body),
    remove: (id) => api.del(`${basePath}/${id}`),
  }
}

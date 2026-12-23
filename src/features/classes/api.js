import { api } from '../../lib/apiClient'

// Class detail reads and enrollment/assignment mutations are isolated here.
export const classesApi = {
  get: (id) => api.get(`/classes/${id}`),
  list: (params) => api.get('/classes', params),
  students: (id) => api.get(`/classes/${id}/students`),
  staffing: (id) => api.get(`/classes/${id}/staffing`),
  enrollments: (params) => api.get('/enrollments', params),
  createEnrollment: (body) => api.post('/enrollments', body),
  updateEnrollment: (id, body) => api.put(`/enrollments/${id}`, body),
  deleteEnrollment: (id) => api.del(`/enrollments/${id}`),
  createAssignment: (body) => api.post('/teaching-assignments', body),
  updateAssignment: (id, body) => api.put(`/teaching-assignments/${id}`, body),
  deleteAssignment: (id) => api.del(`/teaching-assignments/${id}`),
}

export const lookupApi = {
  levels: () => api.get('/levels'),
  streams: () => api.get('/streams'),
  rooms: () => api.get('/rooms'),
  academicYears: () => api.get('/academic-years'),
  subjects: () => api.get('/subjects'),
  teachers: (params) => api.get('/teachers', params),
  students: (params) => api.get('/students', params),
}

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { classesApi, lookupApi } from './api'

const keys = {
  classDetail: (id) => ['class', id],
  classStudents: (id) => ['class', id, 'students'],
  classStaffing: (id) => ['class', id, 'staffing'],
  classes: (params) => ['classes', params],
  students: (params) => ['students', params],
  teachers: (params) => ['teachers', params],
}

export function useClass(id) {
  return useQuery({
    queryKey: keys.classDetail(id),
    queryFn: () => classesApi.get(id),
    enabled: Number.isInteger(id) && id > 0,
  })
}

export function useClassStudents(id) {
  return useQuery({
    queryKey: keys.classStudents(id),
    queryFn: () => classesApi.students(id),
    enabled: Boolean(id),
  })
}

export function useClassStaffing(id) {
  return useQuery({
    queryKey: keys.classStaffing(id),
    queryFn: () => classesApi.staffing(id),
    enabled: Boolean(id),
  })
}

export function useClasses(params) {
  return useQuery({
    queryKey: keys.classes(params),
    queryFn: () => classesApi.list(params),
  })
}

export function useStudentSearch(params) {
  return useQuery({
    queryKey: keys.students(params),
    queryFn: () => lookupApi.students(params),
  })
}

export function useTeachersBySubject(subjectId, params, enabled = true) {
  return useQuery({
    queryKey: keys.teachers({ subjectId, ...params }),
    queryFn: () => lookupApi.teachers({ subjectId, ...params }),
    enabled: Boolean(subjectId) && enabled,
  })
}

export function useLookups() {
  const levels = useQuery({ queryKey: ['levels'], queryFn: lookupApi.levels })
  const streams = useQuery({ queryKey: ['streams'], queryFn: lookupApi.streams })
  const rooms = useQuery({ queryKey: ['rooms'], queryFn: lookupApi.rooms })
  const years = useQuery({ queryKey: ['academicYears'], queryFn: lookupApi.academicYears })
  const subjects = useQuery({ queryKey: ['subjects'], queryFn: lookupApi.subjects })
  return { levels, streams, rooms, years, subjects }
}

export function useClassLookups() {
  const levels = useQuery({ queryKey: ['levels'], queryFn: lookupApi.levels })
  const streams = useQuery({ queryKey: ['streams'], queryFn: lookupApi.streams })
  const years = useQuery({ queryKey: ['academicYears'], queryFn: lookupApi.academicYears })
  return { levels, streams, years }
}

function useClassInvalidate() {
  const qc = useQueryClient()
  return (id) => {
    qc.invalidateQueries({ queryKey: keys.classDetail(id) })
    qc.invalidateQueries({ queryKey: keys.classStudents(id) })
    qc.invalidateQueries({ queryKey: keys.classStaffing(id) })
    qc.invalidateQueries({ queryKey: ['classes'] })
    qc.invalidateQueries({ queryKey: ['students'] })
    qc.invalidateQueries({ queryKey: ['teachers'] })
    qc.invalidateQueries({ queryKey: ['staffingOverview'] })
  }
}

export function useEnrollStudent(classId) {
  const invalidate = useClassInvalidate()
  return useMutation({
    mutationFn: (studentId) => classesApi.createEnrollment({ studentId, classId }),
    onSuccess: () => invalidate(classId),
  })
}

export function useUpdateEnrollment(classId) {
  const invalidate = useClassInvalidate()
  return useMutation({
    mutationFn: ({ enrollmentId, status, studentId }) =>
      classesApi.updateEnrollment(enrollmentId, { classId, studentId, status }),
    onSuccess: () => invalidate(classId),
  })
}

export function useDeleteEnrollment(classId) {
  const invalidate = useClassInvalidate()
  return useMutation({
    mutationFn: (enrollmentId) => classesApi.deleteEnrollment(enrollmentId),
    onSuccess: () => invalidate(classId),
  })
}

export function useAssignTeacher(classId) {
  const invalidate = useClassInvalidate()
  return useMutation({
    mutationFn: ({ subjectId, teacherId }) =>
      classesApi.createAssignment({ classId, subjectId, teacherId }),
    onSuccess: () => invalidate(classId),
  })
}

export function useUpdateAssignment(classId) {
  const invalidate = useClassInvalidate()
  return useMutation({
    mutationFn: ({ assignmentId, subjectId, teacherId }) =>
      classesApi.updateAssignment(assignmentId, { classId, subjectId, teacherId }),
    onSuccess: () => invalidate(classId),
  })
}

export function useDeleteAssignment(classId) {
  const invalidate = useClassInvalidate()
  return useMutation({
    mutationFn: (assignmentId) => classesApi.deleteAssignment(assignmentId),
    onSuccess: () => invalidate(classId),
  })
}

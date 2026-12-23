import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'

export function useCrudList(key, listFn, params) {
  return useQuery({
    queryKey: [...key, params ?? null],
    queryFn: () => listFn(params),
  })
}

export function useCrudMutations({ key, api, extraInvalidate = [] }) {
  const qc = useQueryClient()
  const invalidate = () => {
    qc.invalidateQueries({ queryKey: key })
    for (const k of extraInvalidate) qc.invalidateQueries({ queryKey: k })
  }

  const create = useMutation({
    mutationFn: (body) => api.create(body),
    onSuccess: invalidate,
  })
  const update = useMutation({
    mutationFn: ({ id, body }) => api.update(id, body),
    onSuccess: invalidate,
  })
  const remove = useMutation({
    mutationFn: (id) => api.remove(id),
    onSuccess: invalidate,
  })

  return { create, update, remove }
}

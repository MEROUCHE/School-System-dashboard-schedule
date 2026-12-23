import { QueryClient } from '@tanstack/react-query'

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      retry: (failureCount, error) => {
        // Don't retry client errors (validation/not found/conflict).
        const status = error?.status
        if (status && status >= 400 && status < 500) return false
        return failureCount < 1
      },
    },
  },
})

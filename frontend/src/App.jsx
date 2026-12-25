import { Navigate, Route, Routes } from 'react-router-dom'
import { AppShell } from './components/layout/AppShell'
import { ChangePasswordPage } from './features/auth/ChangePasswordPage'
import { LoginPage } from './features/auth/LoginPage'
import { RequireAuth } from './features/auth/RequireAuth'
import { OverviewPage } from './features/overview/OverviewPage'
import { StudentsPage } from './features/students/StudentsPage'
import { TeachersPage } from './features/teachers/TeachersPage'
import { ClassesPage } from './features/classes/ClassesPage'
import { ClassDetailPage } from './features/classes/ClassDetailPage'
import { SubjectsPage } from './features/subjects/SubjectsPage'
import { RoomsPage } from './features/rooms/RoomsPage'
import { AcademicYearsPage } from './features/academicYears/AcademicYearsPage'
import { LevelsPage } from './features/levels/LevelsPage'
import { StreamsPage } from './features/streams/StreamsPage'
import { CurriculumPage } from './features/curriculum/CurriculumPage'
import { StyleguidePage } from './features/styleguide/StyleguidePage'
import { NotFoundPage } from './features/overview/NotFoundPage'

export function App() {
  return (
    <Routes>
      <Route path="login" element={<LoginPage />} />
      <Route path="change-password" element={<ChangePasswordPage />} />
      <Route element={<RequireAuth />}>
        <Route element={<AppShell />}>
          <Route index element={<OverviewPage />} />
          <Route path="students" element={<StudentsPage />} />
          <Route path="teachers" element={<TeachersPage />} />
          <Route path="classes" element={<ClassesPage />} />
          <Route path="classes/:id" element={<ClassDetailPage />} />
          <Route path="setup" element={<Navigate to="/setup/subjects" replace />} />
          <Route path="setup/subjects" element={<SubjectsPage />} />
          <Route path="setup/rooms" element={<RoomsPage />} />
          <Route path="setup/academic-years" element={<AcademicYearsPage />} />
          <Route path="setup/levels" element={<LevelsPage />} />
          <Route path="setup/streams" element={<StreamsPage />} />
          <Route path="setup/curriculum" element={<CurriculumPage />} />
          <Route path="styleguide" element={<StyleguidePage />} />
          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Route>
    </Routes>
  )
}

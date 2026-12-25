import { useState } from 'react'
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import * as DropdownMenu from '@radix-ui/react-dropdown-menu'
import {
  BookOpen,
  Calendar,
  ChevronDown,
  DoorOpen,
  GraduationCap,
  LayoutDashboard,
  Layers,
  LogOut,
  Menu,
  Route as RouteIcon,
  School,
  Users,
  X,
} from 'lucide-react'
import { strings } from '../../lib/strings'
import { useAuth } from '../../features/auth/authContext'
import './AppShell.css'

const mainNav = [
  { to: '/', label: strings.nav.overview, icon: LayoutDashboard, end: true },
  { to: '/students', label: strings.nav.students, icon: GraduationCap },
  { to: '/teachers', label: strings.nav.teachers, icon: Users },
  { to: '/classes', label: strings.nav.classes, icon: School },
  { to: '/setup/subjects', label: strings.nav.setup, icon: Layers, setup: true },
]

const setupNav = [
  { to: '/setup/subjects', label: strings.setup.subjects, icon: BookOpen },
  { to: '/setup/curriculum', label: strings.setup.curriculum, icon: RouteIcon },
  { to: '/setup/rooms', label: strings.setup.rooms, icon: DoorOpen },
  { to: '/setup/academic-years', label: strings.setup.academicYears, icon: Calendar },
  { to: '/setup/levels', label: strings.setup.levels, icon: Layers },
  { to: '/setup/streams', label: strings.setup.streams, icon: RouteIcon },
]

function isSetupPath(pathname) {
  return pathname.startsWith('/setup')
}

export function AppShell() {
  const location = useLocation()
  const navigate = useNavigate()
  const { session, logout, clearSession, notice, dismissNotice } = useAuth()
  const [mobileOpen, setMobileOpen] = useState(false)
  const [prevPath, setPrevPath] = useState(location.pathname)
  const [loggingOut, setLoggingOut] = useState(false)
  const [menuError, setMenuError] = useState('')
  const showSetup = isSetupPath(location.pathname)

  // Close the mobile menu on navigation (state adjustment during render).
  if (prevPath !== location.pathname) {
    setPrevPath(location.pathname)
    if (mobileOpen) setMobileOpen(false)
  }

  async function handleLogout() {
    if (loggingOut) return
    setLoggingOut(true)
    setMenuError('')
    try {
      await logout()
      clearSession({ signedOut: true })
      navigate('/login', { replace: true })
    } catch (error) {
      setLoggingOut(false)
      if (error?.status === 401) {
        navigate('/login', { replace: true })
        return
      }
      setMenuError(
        error?.status === 0 ? strings.auth.serviceUnavailable : strings.auth.logoutFailed,
      )
    }
  }

  const username = session?.username || 'Administrator'
  const initial = username.slice(0, 1).toUpperCase()

  return (
    <div className="app-shell">
      <a className="skip-link" href="#main-content">
        {strings.nav.skipToContent}
      </a>

      <header className="topbar">
        <div className="topbar-inner">
          <div className="brand">
            <span className="brand-mark" aria-hidden="true">
              L
            </span>
            <span className="brand-name">{strings.appName}</span>
          </div>

          <nav className="main-nav" aria-label={strings.nav.main}>
            {mainNav.map((item) => (
              <NavLink
                key={item.to}
                to={item.to}
                end={item.end}
                className={({ isActive }) =>
                  `main-nav-link ${isActive || (item.setup && showSetup) ? 'is-active' : ''}`
                }
              >
                {item.label}
              </NavLink>
            ))}
          </nav>

          <div className="topbar-right">
            <span className="workspace-label">{strings.nav.workspace}</span>
            <DropdownMenu.Root>
              <DropdownMenu.Trigger asChild>
                <button
                  type="button"
                  className="user-menu-trigger"
                  aria-label={strings.auth.accountMenu(username)}
                >
                  <span className="user-avatar" aria-hidden="true">
                    {initial}
                  </span>
                  <span className="user-menu-name">{username}</span>
                  <ChevronDown size={16} aria-hidden="true" />
                </button>
              </DropdownMenu.Trigger>
              <DropdownMenu.Portal>
                <DropdownMenu.Content className="user-menu-content" align="end" sideOffset={8}>
                  <DropdownMenu.Label className="user-menu-details">
                    <span className="user-menu-detail-name">{username}</span>
                    <span className="user-menu-detail-role">{strings.auth.administrator}</span>
                  </DropdownMenu.Label>
                  <DropdownMenu.Separator className="user-menu-separator" />
                  <DropdownMenu.Item
                    className="user-menu-item"
                    disabled={loggingOut}
                    onSelect={() => handleLogout()}
                  >
                    <LogOut size={16} aria-hidden="true" />
                    <span>{loggingOut ? strings.auth.loggingOut : strings.auth.logout}</span>
                  </DropdownMenu.Item>
                </DropdownMenu.Content>
              </DropdownMenu.Portal>
            </DropdownMenu.Root>
            <button
              type="button"
              className="mobile-menu-toggle"
              aria-expanded={mobileOpen}
              aria-controls="mobile-nav"
              onClick={() => setMobileOpen((v) => !v)}
            >
              {mobileOpen ? (
                <X size={20} aria-hidden="true" />
              ) : (
                <Menu size={20} aria-hidden="true" />
              )}
              <span className="sr-only">{mobileOpen ? strings.nav.close : strings.nav.menu}</span>
            </button>
          </div>
        </div>

        {showSetup && (
          <div className="setup-subnav">
            <nav className="setup-subnav-inner" aria-label={strings.setup.title}>
              {setupNav.map((item) => (
                <NavLink
                  key={item.to}
                  to={item.to}
                  className={({ isActive }) => `setup-link ${isActive ? 'is-active' : ''}`}
                >
                  {item.label}
                </NavLink>
              ))}
            </nav>
          </div>
        )}
      </header>

      {mobileOpen && (
        <div className="mobile-nav" id="mobile-nav">
          <nav aria-label={strings.nav.mobile}>
            <p className="caption mobile-nav-group-label">{strings.nav.navigation}</p>
            <ul className="mobile-nav-list">
              {mainNav.map((item) => {
                const Icon = item.icon
                return (
                  <li key={item.to}>
                    <NavLink
                      to={item.to}
                      end={item.end}
                      className={({ isActive }) =>
                        `mobile-nav-link ${isActive || (item.setup && showSetup) ? 'is-active' : ''}`
                      }
                    >
                      <Icon size={18} aria-hidden="true" />
                      <span>{item.label}</span>
                    </NavLink>
                  </li>
                )
              })}
            </ul>
            <p className="caption mobile-nav-group-label">{strings.setup.title}</p>
            <ul className="mobile-nav-list">
              {setupNav.map((item) => {
                const Icon = item.icon
                return (
                  <li key={item.to}>
                    <NavLink
                      to={item.to}
                      className={({ isActive }) => `mobile-nav-link ${isActive ? 'is-active' : ''}`}
                    >
                      <Icon size={18} aria-hidden="true" />
                      <span>{item.label}</span>
                    </NavLink>
                  </li>
                )
              })}
            </ul>
          </nav>
        </div>
      )}

      <main id="main-content" className="app-main" tabIndex={-1}>
        {notice || menuError ? (
          <div className="shell-notices">
            {notice ? (
              <div
                className={`shell-notice shell-notice-${notice.tone}`}
                role={notice.tone === 'error' ? 'alert' : 'status'}
              >
                <span className="shell-notice-text">{notice.message}</span>
                <button
                  type="button"
                  className="shell-notice-dismiss"
                  onClick={dismissNotice}
                  aria-label={strings.common.dismissNotification}
                >
                  <X size={16} aria-hidden="true" />
                </button>
              </div>
            ) : null}
            {menuError ? (
              <div className="shell-notice shell-notice-error" role="alert">
                <span className="shell-notice-text">{menuError}</span>
                <button
                  type="button"
                  className="shell-notice-dismiss"
                  onClick={() => setMenuError('')}
                  aria-label={strings.common.dismissNotification}
                >
                  <X size={16} aria-hidden="true" />
                </button>
              </div>
            ) : null}
          </div>
        ) : null}
        <div className="app-content">
          <Outlet />
        </div>
      </main>

      <nav className="bottom-tabs" aria-label="Main">
        {mainNav.map((item) => {
          const Icon = item.icon
          return (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.end}
              className={({ isActive }) =>
                `bottom-tab ${isActive || (item.setup && showSetup) ? 'is-active' : ''}`
              }
            >
              <Icon size={20} aria-hidden="true" />
              <span className="bottom-tab-label">{item.label}</span>
            </NavLink>
          )
        })}
      </nav>
    </div>
  )
}

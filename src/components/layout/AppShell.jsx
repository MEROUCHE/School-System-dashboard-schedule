import { useState } from 'react'
import { NavLink, Outlet, useLocation } from 'react-router-dom'
import {
  BookOpen,
  Calendar,
  DoorOpen,
  GraduationCap,
  LayoutDashboard,
  Layers,
  Menu,
  Route as RouteIcon,
  School,
  Users,
  X,
} from 'lucide-react'
import { strings } from '../../lib/strings'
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
  const [mobileOpen, setMobileOpen] = useState(false)
  const [prevPath, setPrevPath] = useState(location.pathname)
  const showSetup = isSetupPath(location.pathname)

  // Close the mobile menu on navigation (state adjustment during render).
  if (prevPath !== location.pathname) {
    setPrevPath(location.pathname)
    if (mobileOpen) setMobileOpen(false)
  }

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

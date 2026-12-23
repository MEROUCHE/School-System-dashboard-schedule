import { useState } from 'react'
import { GraduationCap, Plus } from 'lucide-react'
import { PageHeader } from '../../components/layout/PageHeader'
import { Button } from '../../components/common/Button'
import { StatusBadge } from '../../components/common/StatusBadge'
import { EmptyState } from '../../components/common/EmptyState'
import { Skeleton, SkeletonLines } from '../../components/common/Skeleton'
import { InlineError } from '../../components/common/InlineError'
import { StatStrip } from '../../components/common/StatStrip'
import { BarList } from '../../components/common/BarList'
import { ScoreRing } from '../../components/common/ScoreRing'
import { ToastViewport } from '../../components/common/Toast'
import { strings } from '../../lib/strings'
import './StyleguidePage.css'

const sampleStats = [
  {
    label: 'Students',
    value: '812',
    delta: '+24 this term',
    deltaTone: 'positive',
    caption: 'Across all active classes',
  },
  {
    label: 'Teachers',
    value: '54',
    delta: '2 on leave',
    deltaTone: 'neutral',
    caption: 'Teaching this year',
  },
  { label: 'Classes', value: '21', delta: '1 new', deltaTone: 'positive', caption: '1AS to 3AS' },
  {
    label: 'Subjects',
    value: '18',
    delta: '-1 removed',
    deltaTone: 'negative',
    caption: 'In the curriculum',
  },
]

const sampleBars = [
  { label: '1AS', value: 280 },
  { label: '2AS', value: 312 },
  { label: '3AS', value: 220 },
]

export function StyleguidePage() {
  const [toasts, setToasts] = useState([])
  const addToast = (tone) =>
    setToasts((t) => [
      ...t,
      { id: Date.now() + Math.random(), tone, message: `This is a ${tone} notification.` },
    ])
  const dismiss = (id) => setToasts((t) => t.filter((x) => x.id !== id))

  return (
    <div className="styleguide">
      <PageHeader title={strings.styleguide.title} summary={strings.styleguide.summary} />

      <section className="sg-section">
        <p className="caption sg-label">COLOUR & TYPE</p>
        <div className="sg-card sg-type-grid">
          <div>
            <p className="sg-sample-caption">Page title / sans</p>
            <p className="sg-sans-xl">The quiet dashboard</p>
          </div>
          <div>
            <p className="sg-sample-caption">Editorial summary / serif</p>
            <p className="sg-serif">
              You have 812 students in 21 classes this year. Everything is in order.
            </p>
          </div>
          <div className="sg-swatches">
            {[
              ['--color-ink', 'Ink'],
              ['--color-muted', 'Muted'],
              ['--color-accent', 'Accent'],
              ['--color-success', 'Success'],
              ['--color-danger', 'Danger'],
            ].map(([v, name]) => (
              <div key={v} className="sg-swatch">
                <span className="sg-swatch-color" style={{ background: `var(${v})` }} />
                <span className="sg-swatch-name">{name}</span>
              </div>
            ))}
          </div>
        </div>
      </section>

      <section className="sg-section">
        <p className="caption sg-label">BUTTONS</p>
        <div className="sg-card sg-row">
          <Button variant="primary">Primary action</Button>
          <Button variant="secondary">Secondary</Button>
          <Button variant="ghost">Ghost</Button>
          <Button variant="danger">Delete</Button>
          <Button variant="primary" disabled>
            Disabled
          </Button>
          <Button variant="primary">
            <Plus size={16} aria-hidden="true" /> With icon
          </Button>
        </div>
      </section>

      <section className="sg-section">
        <p className="caption sg-label">STATUS BADGES</p>
        <div className="sg-card sg-row">
          <StatusBadge tone="neutral">Neutral</StatusBadge>
          <StatusBadge tone="accent">Accent</StatusBadge>
          <StatusBadge tone="success">Active</StatusBadge>
          <StatusBadge tone="warning">Pending</StatusBadge>
          <StatusBadge tone="danger">Conflict</StatusBadge>
        </div>
      </section>

      <section className="sg-section">
        <p className="caption sg-label">STAT STRIP</p>
        <StatStrip stats={sampleStats} />
      </section>

      <section className="sg-section sg-two-col">
        <div>
          <p className="caption sg-label">BAR LIST</p>
          <div className="sg-card">
            <BarList items={sampleBars} valueLabel="Students" />
          </div>
        </div>
        <div>
          <p className="caption sg-label">SCORE RING</p>
          <div className="sg-card sg-center">
            <ScoreRing
              value={82}
              label="Attendance"
              caption="Based on recorded presence this term"
            />
          </div>
        </div>
      </section>

      <section className="sg-section">
        <p className="caption sg-label">SKELETON / LOADING</p>
        <div className="sg-card">
          <div className="sg-skeleton-demo">
            <Skeleton height={14} width="40%" />
            <Skeleton height={32} width="25%" />
            <SkeletonLines lines={3} />
          </div>
        </div>
      </section>

      <section className="sg-section">
        <p className="caption sg-label">EMPTY STATE</p>
        <div className="sg-card">
          <EmptyState
            icon={<GraduationCap size={28} />}
            title="No students yet."
            detail="Add your first student to get started."
            action={<Button variant="primary">Add student</Button>}
          />
        </div>
      </section>

      <section className="sg-section">
        <p className="caption sg-label">INLINE ERROR</p>
        <div className="sg-card sg-stack">
          <InlineError
            title="Could not load students"
            detail="The server returned an error. Please try again."
            onRetry={() => {}}
          />
          <InlineError
            title="Network error"
            detail="Could not reach the server. Check that the backend is running."
          />
        </div>
      </section>

      <section className="sg-section">
        <p className="caption sg-label">TOASTS</p>
        <div className="sg-card sg-row">
          <Button variant="secondary" onClick={() => addToast('success')}>
            Success toast
          </Button>
          <Button variant="secondary" onClick={() => addToast('error')}>
            Error toast
          </Button>
          <Button variant="secondary" onClick={() => addToast('info')}>
            Info toast
          </Button>
        </div>
      </section>

      <ToastViewport toasts={toasts} onDismiss={dismiss} />
    </div>
  )
}

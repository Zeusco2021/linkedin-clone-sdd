import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { jobApi, type Job, type JobFilters } from '../../api/jobApi'
import LoadingSpinner from '../../components/ui/LoadingSpinner'

export default function JobsPage() {
  const { t } = useTranslation()
  const [jobs, setJobs] = useState<Job[]>([])
  const [selected, setSelected] = useState<Job | null>(null)
  const [loading, setLoading] = useState(true)
  const [applying, setApplying] = useState(false)
  const [applied, setApplied] = useState<Set<number>>(new Set())
  const [filters, setFilters] = useState<JobFilters>({})

  const loadJobs = async (f: JobFilters = {}) => {
    setLoading(true)
    try {
      const data = await jobApi.getJobs(f)
      setJobs(data.content ?? data)
    } catch {
      setJobs([])
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => { loadJobs() }, [])

  const handleFilterChange = (key: keyof JobFilters, value: string | boolean | undefined) => {
    const next = { ...filters, [key]: value || undefined }
    setFilters(next)
    loadJobs(next)
  }

  const handleApply = async (job: Job) => {
    if (applied.has(job.id)) return
    setApplying(true)
    try {
      await jobApi.applyToJob(job.id, `apply-${job.id}-${Date.now()}`)
      setApplied(prev => new Set(prev).add(job.id))
    } catch {
      // 409 = already applied
      setApplied(prev => new Set(prev).add(job.id))
    } finally {
      setApplying(false)
    }
  }

  return (
    <div className="max-w-5xl mx-auto px-4 py-6 flex gap-5">
      {/* Filters */}
      <aside className="w-56 flex-shrink-0 hidden lg:block">
        <div className="bg-white rounded-lg border border-linkedin-border p-4 space-y-4">
          <h3 className="font-semibold text-linkedin-text text-sm">{t('jobs.filters')}</h3>
          <div>
            <label className="block text-xs font-medium text-linkedin-text-secondary mb-1">{t('jobs.title')}</label>
            <input
              type="text"
              onChange={e => handleFilterChange('title', e.target.value)}
              className="w-full border border-linkedin-border rounded px-2 py-1.5 text-xs focus:outline-none focus:border-linkedin-blue-light"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-linkedin-text-secondary mb-1">{t('jobs.location')}</label>
            <input
              type="text"
              onChange={e => handleFilterChange('location', e.target.value)}
              className="w-full border border-linkedin-border rounded px-2 py-1.5 text-xs focus:outline-none focus:border-linkedin-blue-light"
            />
          </div>
          <div>
            <label className="flex items-center gap-2 text-xs text-linkedin-text cursor-pointer">
              <input
                type="checkbox"
                onChange={e => handleFilterChange('remote', e.target.checked || undefined)}
                className="rounded"
              />
              {t('jobs.remoteOnly')}
            </label>
          </div>
          <div>
            <label className="block text-xs font-medium text-linkedin-text-secondary mb-1">{t('jobs.type')}</label>
            <select
              onChange={e => handleFilterChange('employmentType', e.target.value)}
              className="w-full border border-linkedin-border rounded px-2 py-1.5 text-xs focus:outline-none"
            >
              <option value="">{t('jobs.allTypes')}</option>
              <option value="FULL_TIME">{t('jobs.fullTime')}</option>
              <option value="PART_TIME">{t('jobs.partTime')}</option>
              <option value="CONTRACT">{t('jobs.contract')}</option>
              <option value="INTERNSHIP">{t('jobs.internship')}</option>
            </select>
          </div>
        </div>
      </aside>

      {/* Job list */}
      <div className="flex-1 min-w-0 flex gap-4">
        <div className="flex-1 space-y-2">
          {loading ? (
            <div className="flex justify-center py-12"><LoadingSpinner /></div>
          ) : jobs.length === 0 ? (
            <div className="bg-white rounded-lg border border-linkedin-border p-8 text-center text-sm text-linkedin-text-secondary">
              {t('jobs.noResults')}
            </div>
          ) : (
            jobs.map(job => (
              <button
                key={job.id}
                onClick={() => setSelected(job)}
                className={`w-full text-left bg-white rounded-lg border p-4 hover:shadow-sm transition-shadow
                  ${selected?.id === job.id ? 'border-linkedin-blue-light' : 'border-linkedin-border'}`}
              >
                <div className="flex items-start gap-3">
                  <div className="w-10 h-10 bg-gray-100 rounded flex items-center justify-center text-lg flex-shrink-0">🏢</div>
                  <div className="flex-1 min-w-0">
                    <p className="text-sm font-semibold text-linkedin-text truncate">{job.title}</p>
                    <p className="text-xs text-linkedin-text-secondary">{job.companyName}</p>
                    <p className="text-xs text-linkedin-text-secondary mt-0.5">
                      {job.location ?? t('jobs.locationNotSpecified')}
                      {job.remote && <span className="ml-1 text-green-600">· {t('jobs.remote')}</span>}
                    </p>
                    <div className="flex gap-2 mt-1.5">
                      <span className="text-xs bg-gray-100 text-linkedin-text-secondary px-2 py-0.5 rounded-full">
                        {job.employmentType.replace('_', ' ')}
                      </span>
                      {job.salaryMin && (
                        <span className="text-xs text-green-600 font-medium">
                          ${job.salaryMin.toLocaleString()}+
                        </span>
                      )}
                    </div>
                  </div>
                </div>
              </button>
            ))
          )}
        </div>

        {/* Job detail */}
        {selected && (
          <div className="w-80 flex-shrink-0 hidden xl:block">
            <div className="bg-white rounded-lg border border-linkedin-border p-5 sticky top-20">
              <h2 className="text-base font-semibold text-linkedin-text mb-1">{selected.title}</h2>
              <p className="text-sm text-linkedin-text-secondary mb-1">{selected.companyName}</p>
              <p className="text-xs text-linkedin-text-secondary mb-3">
                {selected.location ?? t('jobs.locationNotSpecified')}
                {selected.remote && ` · ${t('jobs.remote')}`}
              </p>
              <button
                onClick={() => handleApply(selected)}
                disabled={applying || applied.has(selected.id)}
                className="w-full bg-linkedin-blue-light text-white rounded-full py-2 text-sm font-semibold hover:bg-linkedin-blue disabled:opacity-60 mb-4"
              >
                {applied.has(selected.id) ? t('jobs.applied') : applying ? <LoadingSpinner size="sm" /> : t('jobs.applyNow')}
              </button>
              <hr className="border-linkedin-border mb-3" />
              <h3 className="text-xs font-semibold text-linkedin-text mb-2">{t('jobs.description')}</h3>
              <p className="text-xs text-linkedin-text whitespace-pre-wrap leading-relaxed">{selected.description}</p>
            </div>
          </div>
        )}
      </div>
    </div>
  )
}

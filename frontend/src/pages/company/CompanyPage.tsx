import { useEffect, useState } from 'react'
import { useParams, Link } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { companyApi, type Company } from '../../api/companyApi'
import { jobApi, type Job } from '../../api/jobApi'
import LoadingSpinner from '../../components/ui/LoadingSpinner'

export default function CompanyPage() {
  const { id } = useParams<{ id: string }>()
  const { t } = useTranslation()
  const [company, setCompany] = useState<Company | null>(null)
  const [jobs, setJobs] = useState<Job[]>([])
  const [loading, setLoading] = useState(true)
  const [following, setFollowing] = useState(false)

  useEffect(() => {
    if (!id) return
    setLoading(true)
    Promise.all([
      companyApi.getCompany(Number(id)),
      jobApi.getJobs({ companyId: Number(id), page: 0, size: 5 }),
    ])
      .then(([comp, jobData]) => {
        setCompany(comp)
        setFollowing(comp.isFollowing)
        setJobs(jobData.content ?? jobData)
      })
      .catch(() => {})
      .finally(() => setLoading(false))
  }, [id])

  const handleFollowToggle = async () => {
    if (!company) return
    const wasFollowing = following
    setFollowing(!wasFollowing)
    try {
      if (wasFollowing) await companyApi.unfollow(company.id)
      else await companyApi.follow(company.id)
      setCompany(c => c ? {
        ...c,
        followerCount: c.followerCount + (wasFollowing ? -1 : 1),
        isFollowing: !wasFollowing,
      } : c)
    } catch {
      setFollowing(wasFollowing)
    }
  }

  if (loading) return <div className="flex justify-center py-20"><LoadingSpinner /></div>
  if (!company) return <div className="text-center py-20 text-linkedin-text-secondary">{t('errors.companyNotFound')}</div>

  return (
    <div className="max-w-4xl mx-auto px-4 py-6 space-y-4">
      {/* Header */}
      <div className="bg-white rounded-lg border border-linkedin-border overflow-hidden">
        <div className="h-32 bg-gradient-to-r from-gray-700 to-gray-900 relative">
          {company.bannerUrl && (
            <img src={company.bannerUrl} alt="" className="w-full h-full object-cover" />
          )}
        </div>
        <div className="px-6 pb-5 -mt-8">
          <div className="flex items-end justify-between">
            <div className="w-16 h-16 bg-white rounded-lg border-2 border-white shadow flex items-center justify-center text-3xl overflow-hidden">
              {company.logoUrl
                ? <img src={company.logoUrl} alt={company.name} className="w-full h-full object-cover" />
                : '🏢'}
            </div>
            <button
              onClick={handleFollowToggle}
              className={`rounded-full px-5 py-1.5 text-sm font-semibold border transition-colors mt-10
                ${following
                  ? 'border-linkedin-border text-linkedin-text hover:bg-gray-50'
                  : 'border-linkedin-blue-light text-linkedin-blue-light hover:bg-blue-50'}`}
            >
              {following ? t('company.following') : t('company.follow')}
            </button>
          </div>
          <h1 className="text-xl font-semibold text-linkedin-text mt-3">{company.name}</h1>
          {company.industry && <p className="text-sm text-linkedin-text-secondary">{company.industry}</p>}
          <p className="text-xs text-linkedin-text-secondary mt-1">
            {company.followerCount.toLocaleString()} {t('company.followers')}
            {company.employeeCount > 0 && ` · ${company.employeeCount.toLocaleString()} ${t('company.employees')}`}
          </p>
          {company.website && (
            <a
              href={company.website}
              target="_blank"
              rel="noopener noreferrer"
              className="text-xs text-linkedin-blue-light hover:underline mt-1 block"
            >
              {company.website}
            </a>
          )}
        </div>
      </div>

      {/* About */}
      {company.description && (
        <div className="bg-white rounded-lg border border-linkedin-border p-5">
          <h2 className="font-semibold text-linkedin-text mb-3">{t('company.about')}</h2>
          <p className="text-sm text-linkedin-text whitespace-pre-wrap leading-relaxed">{company.description}</p>
        </div>
      )}

      {/* Active jobs */}
      {jobs.length > 0 && (
        <div className="bg-white rounded-lg border border-linkedin-border p-5">
          <h2 className="font-semibold text-linkedin-text mb-3">{t('company.openJobs')}</h2>
          <ul className="space-y-3">
            {jobs.map(job => (
              <li key={job.id} className="flex items-center justify-between">
                <div>
                  <p className="text-sm font-semibold text-linkedin-text">{job.title}</p>
                  <p className="text-xs text-linkedin-text-secondary">
                    {job.location ?? t('jobs.locationNotSpecified')}
                    {job.remote && ` · ${t('jobs.remote')}`}
                  </p>
                </div>
                <Link
                  to={`/jobs?highlight=${job.id}`}
                  className="text-xs text-linkedin-blue-light font-semibold hover:underline flex-shrink-0"
                >
                  {t('jobs.viewJob')}
                </Link>
              </li>
            ))}
          </ul>
        </div>
      )}
    </div>
  )
}

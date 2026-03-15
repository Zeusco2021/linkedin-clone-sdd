import { useEffect, useState } from 'react'
import { useParams } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { useAppSelector } from '../../store/hooks'
import { userApi, type UserProfile, type Experience } from '../../api/userApi'
import Avatar from '../../components/ui/Avatar'
import LoadingSpinner from '../../components/ui/LoadingSpinner'

export default function ProfilePage() {
  const { userId } = useParams<{ userId: string }>()
  const { t } = useTranslation()
  const currentUser = useAppSelector(s => s.auth.user)
  const isOwn = currentUser?.userId === userId

  const [profile, setProfile] = useState<UserProfile | null>(null)
  const [loading, setLoading] = useState(true)
  const [editingAbout, setEditingAbout] = useState(false)
  const [aboutText, setAboutText] = useState('')
  const [connecting, setConnecting] = useState(false)

  useEffect(() => {
    if (!userId) return
    setLoading(true)
    userApi.getProfile(Number(userId))
      .then(p => { setProfile(p); setAboutText(p.about ?? '') })
      .catch(() => {})
      .finally(() => setLoading(false))
  }, [userId])

  const handleSaveAbout = async () => {
    if (!profile) return
    const updated = await userApi.updateProfile(profile.userId, { about: aboutText })
    setProfile(updated)
    setEditingAbout(false)
  }

  const handleConnect = async () => {
    if (!currentUser || !profile) return
    setConnecting(true)
    try {
      await userApi.requestConnection(Number(currentUser.userId), profile.userId)
    } finally {
      setConnecting(false)
    }
  }

  if (loading) return <div className="flex justify-center py-20"><LoadingSpinner /></div>
  if (!profile) return <div className="text-center py-20 text-linkedin-text-secondary">{t('errors.profileNotFound')}</div>

  return (
    <div className="max-w-3xl mx-auto px-4 py-6 space-y-3">
      {/* Header card */}
      <div className="bg-white rounded-lg border border-linkedin-border overflow-hidden">
        <div className="h-32 bg-gradient-to-r from-linkedin-blue to-linkedin-blue-light relative">
          {profile.bannerPhoto && (
            <img src={profile.bannerPhoto} alt="" className="w-full h-full object-cover" />
          )}
        </div>
        <div className="px-6 pb-5 -mt-12">
          <div className="flex items-end justify-between">
            <Avatar src={profile.profilePhoto} name={profile.fullName} size="xl" className="border-4 border-white" />
            <div className="flex gap-2 mt-14">
              {isOwn ? (
                <button className="border border-linkedin-blue-light text-linkedin-blue-light rounded-full px-4 py-1.5 text-sm font-semibold hover:bg-blue-50">
                  {t('profile.editProfile')}
                </button>
              ) : (
                <>
                  <button
                    onClick={handleConnect}
                    disabled={connecting}
                    className="bg-linkedin-blue-light text-white rounded-full px-4 py-1.5 text-sm font-semibold hover:bg-linkedin-blue disabled:opacity-60"
                  >
                    {connecting ? <LoadingSpinner size="sm" /> : t('profile.connect')}
                  </button>
                  <button className="border border-linkedin-border text-linkedin-text rounded-full px-4 py-1.5 text-sm font-semibold hover:bg-gray-50">
                    {t('profile.message')}
                  </button>
                </>
              )}
            </div>
          </div>
          <h1 className="text-xl font-semibold text-linkedin-text mt-3">{profile.fullName}</h1>
          {profile.headline && <p className="text-sm text-linkedin-text mt-0.5">{profile.headline}</p>}
          {profile.location && <p className="text-xs text-linkedin-text-secondary mt-1">{profile.location}</p>}
          {profile.openToWork && (
            <span className="inline-block mt-2 text-xs bg-green-100 text-green-700 rounded-full px-3 py-0.5 font-semibold">
              {t('profile.openToWork')}
            </span>
          )}
        </div>
      </div>

      {/* About */}
      <div className="bg-white rounded-lg border border-linkedin-border p-5">
        <div className="flex items-center justify-between mb-3">
          <h2 className="font-semibold text-linkedin-text">{t('profile.about')}</h2>
          {isOwn && !editingAbout && (
            <button onClick={() => setEditingAbout(true)} className="text-xs text-linkedin-blue-light hover:underline">
              {t('common.edit')}
            </button>
          )}
        </div>
        {editingAbout ? (
          <div>
            <textarea
              value={aboutText}
              onChange={e => setAboutText(e.target.value)}
              rows={4}
              className="w-full border border-linkedin-border rounded px-3 py-2 text-sm focus:outline-none focus:border-linkedin-blue-light resize-none"
            />
            <div className="flex gap-2 mt-2">
              <button onClick={handleSaveAbout} className="bg-linkedin-blue-light text-white rounded-full px-4 py-1 text-sm font-semibold hover:bg-linkedin-blue">
                {t('common.save')}
              </button>
              <button onClick={() => setEditingAbout(false)} className="border border-linkedin-border rounded-full px-4 py-1 text-sm hover:bg-gray-50">
                {t('common.cancel')}
              </button>
            </div>
          </div>
        ) : (
          <p className="text-sm text-linkedin-text whitespace-pre-wrap">
            {profile.about || <span className="text-linkedin-text-secondary italic">{t('profile.noAbout')}</span>}
          </p>
        )}
      </div>

      {/* Experience */}
      <ExperienceSection experiences={profile.experiences} isOwn={isOwn} />

      {/* Skills */}
      <SkillsSection skills={profile.skills} isOwn={isOwn} />

      {/* Education */}
      {profile.educations.length > 0 && (
        <div className="bg-white rounded-lg border border-linkedin-border p-5">
          <h2 className="font-semibold text-linkedin-text mb-3">{t('profile.education')}</h2>
          <ul className="space-y-3">
            {profile.educations.map(edu => (
              <li key={edu.id} className="flex gap-3">
                <div className="w-10 h-10 bg-gray-100 rounded flex items-center justify-center text-lg flex-shrink-0">🎓</div>
                <div>
                  <p className="text-sm font-semibold text-linkedin-text">{edu.institution}</p>
                  {edu.degree && <p className="text-xs text-linkedin-text-secondary">{edu.degree}{edu.fieldStudy ? `, ${edu.fieldStudy}` : ''}</p>}
                  {(edu.startYear || edu.endYear) && (
                    <p className="text-xs text-linkedin-text-secondary">{edu.startYear} – {edu.endYear ?? t('profile.present')}</p>
                  )}
                </div>
              </li>
            ))}
          </ul>
        </div>
      )}
    </div>
  )
}

function ExperienceSection({ experiences, isOwn }: { experiences: Experience[]; isOwn: boolean }) {
  const { t } = useTranslation()
  return (
    <div className="bg-white rounded-lg border border-linkedin-border p-5">
      <div className="flex items-center justify-between mb-3">
        <h2 className="font-semibold text-linkedin-text">{t('profile.experience')}</h2>
        {isOwn && (
          <button className="text-xs text-linkedin-blue-light hover:underline">{t('common.add')}</button>
        )}
      </div>
      {experiences.length === 0 ? (
        <p className="text-sm text-linkedin-text-secondary italic">{t('profile.noExperience')}</p>
      ) : (
        <ul className="space-y-4">
          {experiences.map(exp => (
            <li key={exp.id} className="flex gap-3">
              <div className="w-10 h-10 bg-gray-100 rounded flex items-center justify-center text-lg flex-shrink-0">🏢</div>
              <div>
                <p className="text-sm font-semibold text-linkedin-text">{exp.title}</p>
                <p className="text-xs text-linkedin-text-secondary">{exp.companyName}</p>
                <p className="text-xs text-linkedin-text-secondary">
                  {exp.startDate} – {exp.current ? t('profile.present') : (exp.endDate ?? '')}
                  {exp.location ? ` · ${exp.location}` : ''}
                </p>
                {exp.description && <p className="text-xs text-linkedin-text mt-1">{exp.description}</p>}
              </div>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}

function SkillsSection({ skills, isOwn }: { skills: string[]; isOwn: boolean }) {
  const { t } = useTranslation()
  return (
    <div className="bg-white rounded-lg border border-linkedin-border p-5">
      <div className="flex items-center justify-between mb-3">
        <h2 className="font-semibold text-linkedin-text">{t('profile.skills')}</h2>
        {isOwn && (
          <button className="text-xs text-linkedin-blue-light hover:underline">{t('common.edit')}</button>
        )}
      </div>
      {skills.length === 0 ? (
        <p className="text-sm text-linkedin-text-secondary italic">{t('profile.noSkills')}</p>
      ) : (
        <div className="flex flex-wrap gap-2">
          {skills.map(skill => (
            <span key={skill} className="bg-blue-50 text-linkedin-blue-light text-xs px-3 py-1 rounded-full font-medium">
              {skill}
            </span>
          ))}
        </div>
      )}
    </div>
  )
}

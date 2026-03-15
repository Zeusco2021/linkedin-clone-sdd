import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { useAppSelector } from '../../store/hooks'
import { userApi } from '../../api/userApi'
import LoadingSpinner from '../../components/ui/LoadingSpinner'

const SKILL_SUGGESTIONS = ['JavaScript', 'TypeScript', 'React', 'Java', 'Spring Boot', 'Python', 'SQL', 'AWS', 'Docker', 'Kubernetes']

export default function OnboardingPage() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const user = useAppSelector(s => s.auth.user)

  const [step, setStep] = useState(1)
  const [headline, setHeadline] = useState('')
  const [location, setLocation] = useState('')
  const [skills, setSkills] = useState<string[]>([])
  const [skillInput, setSkillInput] = useState('')
  const [loading, setLoading] = useState(false)

  const addSkill = (skill: string) => {
    const trimmed = skill.trim()
    if (trimmed && !skills.includes(trimmed)) setSkills(prev => [...prev, trimmed])
    setSkillInput('')
  }

  const removeSkill = (skill: string) => setSkills(prev => prev.filter(s => s !== skill))

  const handleFinish = async () => {
    if (!user) return
    setLoading(true)
    try {
      await userApi.updateProfile(Number(user.userId), { headline, location })
      if (skills.length > 0) await userApi.updateSkills(Number(user.userId), skills)
      navigate('/')
    } catch {
      navigate('/')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="min-h-screen bg-linkedin-bg flex items-center justify-center px-4">
      <div className="bg-white rounded-lg shadow-lg w-full max-w-md p-8">
        {/* Progress */}
        <div className="flex gap-1 mb-6">
          {[1, 2].map(n => (
            <div key={n} className={`h-1 flex-1 rounded-full ${n <= step ? 'bg-linkedin-blue-light' : 'bg-gray-200'}`} />
          ))}
        </div>

        {step === 1 && (
          <>
            <h2 className="text-xl font-semibold text-linkedin-text mb-1">{t('onboarding.step1Title')}</h2>
            <p className="text-sm text-linkedin-text-secondary mb-5">{t('onboarding.step1Subtitle')}</p>
            <div className="space-y-4">
              <div>
                <label className="block text-sm font-medium text-linkedin-text mb-1">{t('onboarding.headline')}</label>
                <input
                  type="text"
                  value={headline}
                  onChange={e => setHeadline(e.target.value)}
                  placeholder={t('onboarding.headlinePlaceholder')}
                  className="w-full border border-linkedin-border rounded px-3 py-2 text-sm focus:outline-none focus:border-linkedin-blue-light"
                />
              </div>
              <div>
                <label className="block text-sm font-medium text-linkedin-text mb-1">{t('onboarding.location')}</label>
                <input
                  type="text"
                  value={location}
                  onChange={e => setLocation(e.target.value)}
                  placeholder={t('onboarding.locationPlaceholder')}
                  className="w-full border border-linkedin-border rounded px-3 py-2 text-sm focus:outline-none focus:border-linkedin-blue-light"
                />
              </div>
            </div>
            <button
              onClick={() => setStep(2)}
              className="mt-6 w-full bg-linkedin-blue-light text-white rounded-full py-2 font-semibold text-sm hover:bg-linkedin-blue"
            >
              {t('common.next')}
            </button>
          </>
        )}

        {step === 2 && (
          <>
            <h2 className="text-xl font-semibold text-linkedin-text mb-1">{t('onboarding.step2Title')}</h2>
            <p className="text-sm text-linkedin-text-secondary mb-5">{t('onboarding.step2Subtitle')}</p>

            <div className="flex gap-2 mb-3">
              <input
                type="text"
                value={skillInput}
                onChange={e => setSkillInput(e.target.value)}
                onKeyDown={e => { if (e.key === 'Enter') { e.preventDefault(); addSkill(skillInput) } }}
                placeholder={t('onboarding.skillPlaceholder')}
                className="flex-1 border border-linkedin-border rounded px-3 py-2 text-sm focus:outline-none focus:border-linkedin-blue-light"
              />
              <button
                onClick={() => addSkill(skillInput)}
                className="px-4 py-2 bg-linkedin-blue-light text-white rounded text-sm font-semibold hover:bg-linkedin-blue"
              >
                {t('common.add')}
              </button>
            </div>

            <div className="flex flex-wrap gap-2 mb-4 min-h-[40px]">
              {skills.map(s => (
                <span key={s} className="flex items-center gap-1 bg-blue-50 text-linkedin-blue-light text-xs px-2 py-1 rounded-full">
                  {s}
                  <button onClick={() => removeSkill(s)} className="hover:text-red-500">×</button>
                </span>
              ))}
            </div>

            <p className="text-xs text-linkedin-text-secondary mb-2">{t('onboarding.suggestions')}</p>
            <div className="flex flex-wrap gap-2 mb-6">
              {SKILL_SUGGESTIONS.filter(s => !skills.includes(s)).map(s => (
                <button
                  key={s}
                  onClick={() => addSkill(s)}
                  className="text-xs border border-linkedin-border rounded-full px-3 py-1 hover:bg-gray-50"
                >
                  + {s}
                </button>
              ))}
            </div>

            <div className="flex gap-3">
              <button
                onClick={() => setStep(1)}
                className="flex-1 border border-linkedin-border text-linkedin-text rounded-full py-2 text-sm font-semibold hover:bg-gray-50"
              >
                {t('common.back')}
              </button>
              <button
                onClick={handleFinish}
                disabled={loading}
                className="flex-1 bg-linkedin-blue-light text-white rounded-full py-2 font-semibold text-sm hover:bg-linkedin-blue disabled:opacity-60 flex items-center justify-center gap-2"
              >
                {loading ? <LoadingSpinner size="sm" /> : t('onboarding.finish')}
              </button>
            </div>
          </>
        )}
      </div>
    </div>
  )
}

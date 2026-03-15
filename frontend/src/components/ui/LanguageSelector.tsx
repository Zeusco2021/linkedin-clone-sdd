import { useTranslation } from 'react-i18next'

export default function LanguageSelector() {
  const { i18n } = useTranslation()
  const current = i18n.language.startsWith('es') ? 'es' : 'en'

  return (
    <select
      value={current}
      onChange={(e) => i18n.changeLanguage(e.target.value)}
      className="text-xs border border-gray-300 rounded px-2 py-1 bg-white text-linkedin-text-secondary
                 focus:outline-none focus:border-linkedin-blue-light cursor-pointer"
      aria-label="Seleccionar idioma / Select language"
    >
      <option value="es">Español</option>
      <option value="en">English</option>
    </select>
  )
}

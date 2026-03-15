import { useEffect, useState } from 'react'
import { useSearchParams, Link } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { searchApi, type SearchResult, type SearchType } from '../../api/searchApi'
import Avatar from '../../components/ui/Avatar'
import LoadingSpinner from '../../components/ui/LoadingSpinner'

const TABS: { key: SearchType | 'all'; label: string }[] = [
  { key: 'all',       label: 'search.all' },
  { key: 'users',     label: 'search.people' },
  { key: 'jobs',      label: 'search.jobs' },
  { key: 'companies', label: 'search.companies' },
  { key: 'posts',     label: 'search.posts' },
]

export default function SearchPage() {
  const { t } = useTranslation()
  const [searchParams] = useSearchParams()
  const query = searchParams.get('q') ?? ''
  const [activeTab, setActiveTab] = useState<SearchType | 'all'>('all')
  const [results, setResults] = useState<SearchResult[]>([])
  const [loading, setLoading] = useState(false)
  const [page, setPage] = useState(0)
  const [hasMore, setHasMore] = useState(false)

  useEffect(() => {
    if (!query) return
    setLoading(true)
    setPage(0)
    searchApi.search(query, activeTab === 'all' ? undefined : activeTab, 0)
      .then(data => {
        setResults(data.content)
        setHasMore(!data.last)
      })
      .catch(() => setResults([]))
      .finally(() => setLoading(false))
  }, [query, activeTab])

  const loadMore = async () => {
    const next = page + 1
    const data = await searchApi.search(query, activeTab === 'all' ? undefined : activeTab, next)
    setResults(prev => [...prev, ...data.content])
    setHasMore(!data.last)
    setPage(next)
  }

  return (
    <div className="max-w-4xl mx-auto px-4 py-6">
      {query && (
        <p className="text-sm text-linkedin-text-secondary mb-4">
          {t('search.resultsFor')} <span className="font-semibold text-linkedin-text">"{query}"</span>
        </p>
      )}

      {/* Tabs */}
      <div className="flex gap-1 border-b border-linkedin-border mb-5 overflow-x-auto">
        {TABS.map(tab => (
          <button
            key={tab.key}
            onClick={() => setActiveTab(tab.key)}
            className={`px-4 py-2 text-sm font-medium whitespace-nowrap border-b-2 transition-colors
              ${activeTab === tab.key
                ? 'border-linkedin-text text-linkedin-text'
                : 'border-transparent text-linkedin-text-secondary hover:text-linkedin-text'}`}
          >
            {t(tab.label)}
          </button>
        ))}
      </div>

      {!query ? (
        <div className="text-center py-16 text-linkedin-text-secondary text-sm">{t('search.enterQuery')}</div>
      ) : loading ? (
        <div className="flex justify-center py-12"><LoadingSpinner /></div>
      ) : results.length === 0 ? (
        <div className="text-center py-12 text-linkedin-text-secondary text-sm">{t('search.noResults')}</div>
      ) : (
        <>
          <div className="space-y-2">
            {results.map(result => (
              <SearchResultCard key={`${result.type}-${result.id}`} result={result} />
            ))}
          </div>
          {hasMore && (
            <div className="flex justify-center mt-6">
              <button
                onClick={loadMore}
                className="border border-linkedin-border rounded-full px-6 py-2 text-sm font-semibold text-linkedin-text hover:bg-gray-50"
              >
                {t('common.loadMore')}
              </button>
            </div>
          )}
        </>
      )}
    </div>
  )
}

function SearchResultCard({ result }: { result: SearchResult }) {
  const { t } = useTranslation()

  const href = result.type === 'users'
    ? `/profile/${result.id}`
    : result.type === 'companies'
    ? `/companies/${result.id}`
    : result.type === 'jobs'
    ? `/jobs?highlight=${result.id}`
    : '#'

  return (
    <Link
      to={href}
      className="flex items-center gap-4 bg-white rounded-lg border border-linkedin-border p-4 hover:shadow-sm transition-shadow"
    >
      {result.type === 'users' || result.type === 'companies' ? (
        <Avatar src={result.imageUrl} name={result.title} size="md" />
      ) : (
        <div className="w-10 h-10 bg-gray-100 rounded flex items-center justify-center text-lg flex-shrink-0">
          {result.type === 'jobs' ? '💼' : '📝'}
        </div>
      )}
      <div className="flex-1 min-w-0">
        <p className="text-sm font-semibold text-linkedin-text truncate">{result.title}</p>
        {result.subtitle && <p className="text-xs text-linkedin-text-secondary truncate">{result.subtitle}</p>}
        <span className="text-xs text-linkedin-text-secondary capitalize">{t(`search.${result.type}`)}</span>
      </div>
    </Link>
  )
}

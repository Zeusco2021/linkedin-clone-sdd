import { useEffect, useRef, useState, useCallback } from 'react'
import { useTranslation } from 'react-i18next'
import { postApi, type Post } from '../../api/postApi'
import Sidebar from '../../components/layout/Sidebar'
import RightPanel from '../../components/layout/RightPanel'
import FeedPost from '../../components/feed/FeedPost'
import CreatePostModal from '../../components/feed/CreatePostModal'
import LoadingSpinner from '../../components/ui/LoadingSpinner'

export default function HomePage() {
  const { t } = useTranslation()
  const [posts, setPosts] = useState<Post[]>([])
  const [page, setPage] = useState(0)
  const [hasMore, setHasMore] = useState(true)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const observerRef = useRef<IntersectionObserver | null>(null)
  const sentinelRef = useRef<HTMLDivElement | null>(null)

  const loadFeed = useCallback(async (pageNum: number) => {
    if (loading) return
    setLoading(true)
    setError(null)
    try {
      const data = await postApi.getFeed(pageNum)
      setPosts(prev => pageNum === 0 ? data.content : [...prev, ...data.content])
      setHasMore(!data.last)
      setPage(pageNum)
    } catch {
      setError(t('errors.loadFeed'))
    } finally {
      setLoading(false)
    }
  }, [loading, t])

  // Initial load
  useEffect(() => { loadFeed(0) }, []) // eslint-disable-line react-hooks/exhaustive-deps

  // Infinite scroll
  useEffect(() => {
    if (!sentinelRef.current) return
    observerRef.current = new IntersectionObserver(
      ([entry]) => { if (entry.isIntersecting && hasMore && !loading) loadFeed(page + 1) },
      { threshold: 0.1 }
    )
    observerRef.current.observe(sentinelRef.current)
    return () => observerRef.current?.disconnect()
  }, [hasMore, loading, page, loadFeed])

  const handlePostCreated = (post: Post) => setPosts(prev => [post, ...prev])
  const handlePostDeleted = (id: number) => setPosts(prev => prev.filter(p => p.id !== id))

  return (
    <div className="max-w-6xl mx-auto px-4 py-6 flex gap-5">
      <Sidebar />

      <section className="flex-1 min-w-0 space-y-3">
        <CreatePostModal onCreated={handlePostCreated} />

        {error && (
          <div className="bg-red-50 border border-red-200 rounded-lg p-4 text-sm text-red-700 text-center">
            {error}
            <button onClick={() => loadFeed(0)} className="ml-2 underline">{t('common.retry')}</button>
          </div>
        )}

        {posts.map(post => (
          <FeedPost key={post.id} post={post} onDeleted={handlePostDeleted} />
        ))}

        {/* Sentinel for infinite scroll */}
        <div ref={sentinelRef} className="h-4" />

        {loading && (
          <div className="flex justify-center py-6">
            <LoadingSpinner />
          </div>
        )}

        {!hasMore && posts.length > 0 && (
          <p className="text-center text-xs text-linkedin-text-secondary py-4">{t('feed.noMorePosts')}</p>
        )}

        {!loading && posts.length === 0 && !error && (
          <div className="bg-white rounded-lg border border-linkedin-border p-8 text-center text-sm text-linkedin-text-secondary">
            {t('feed.empty')}
          </div>
        )}
      </section>

      <RightPanel />
    </div>
  )
}

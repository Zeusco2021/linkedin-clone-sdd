import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { useAppSelector } from '../../store/hooks'
import { postApi, type Post } from '../../api/postApi'
import Avatar from '../ui/Avatar'
import ReactionBar from './ReactionBar'

interface Props {
  post: Post
  onDeleted?: (id: number) => void
}

export default function FeedPost({ post, onDeleted }: Props) {
  const { t } = useTranslation()
  const currentUser = useAppSelector(s => s.auth.user)
  const [showComments, setShowComments] = useState(false)
  const [commentText, setCommentText] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [expanded, setExpanded] = useState(false)

  const isOwner = String(post.authorId) === currentUser?.userId
  const contentPreview = post.content.length > 300 && !expanded
    ? post.content.slice(0, 300) + '…'
    : post.content

  const handleDelete = async () => {
    if (!confirm(t('post.confirmDelete'))) return
    await postApi.deletePost(post.id)
    onDeleted?.(post.id)
  }

  const handleComment = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!commentText.trim()) return
    setSubmitting(true)
    try {
      await postApi.addComment(post.id, commentText.trim())
      setCommentText('')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <article className="bg-white rounded-lg border border-linkedin-border overflow-hidden">
      <div className="p-4">
        {/* Author */}
        <div className="flex items-start justify-between mb-3">
          <div className="flex items-center gap-3">
            <Link to={`/profile/${post.authorId}`}>
              <Avatar src={undefined} name={String(post.authorId)} size="md" />
            </Link>
            <div>
              <Link to={`/profile/${post.authorId}`} className="text-sm font-semibold text-linkedin-text hover:underline">
                {t('post.author')} #{post.authorId}
              </Link>
              <p className="text-xs text-linkedin-text-secondary">
                {new Date(post.createdAt).toLocaleDateString()}
              </p>
            </div>
          </div>
          {isOwner && (
            <button
              onClick={handleDelete}
              className="text-xs text-linkedin-text-secondary hover:text-red-500 px-2 py-1"
            >
              ✕
            </button>
          )}
        </div>

        {/* Content */}
        <p className="text-sm text-linkedin-text whitespace-pre-wrap leading-relaxed">
          {contentPreview}
          {post.content.length > 300 && (
            <button
              onClick={() => setExpanded(v => !v)}
              className="ml-1 text-linkedin-blue-light text-xs font-semibold hover:underline"
            >
              {expanded ? t('common.seeLess') : t('common.seeMore')}
            </button>
          )}
        </p>

        {/* Media */}
        {post.mediaUrl && post.mediaType?.startsWith('image') && (
          <img
            src={post.mediaUrl}
            alt=""
            className="mt-3 w-full rounded-lg object-cover max-h-96"
            loading="lazy"
          />
        )}
        {post.mediaUrl && post.mediaType?.startsWith('video') && (
          <video
            src={post.mediaUrl}
            controls
            className="mt-3 w-full rounded-lg max-h-96"
          />
        )}

        <ReactionBar
          postId={post.id}
          reactionCount={post.reactionCount}
          commentCount={post.commentCount}
          onCommentClick={() => setShowComments(v => !v)}
        />
      </div>

      {/* Comments section */}
      {showComments && (
        <div className="border-t border-linkedin-border px-4 py-3 bg-gray-50">
          {post.topComments.map(c => (
            <div key={c.id} className="flex gap-2 mb-2">
              <Avatar src={undefined} name={String(c.authorId)} size="sm" />
              <div className="bg-white rounded-lg px-3 py-2 text-xs text-linkedin-text flex-1 border border-linkedin-border">
                <span className="font-semibold block">#{c.authorId}</span>
                {c.content}
              </div>
            </div>
          ))}
          <form onSubmit={handleComment} className="flex gap-2 mt-2">
            <Avatar src={undefined} name={currentUser?.email} size="sm" />
            <input
              type="text"
              value={commentText}
              onChange={e => setCommentText(e.target.value)}
              placeholder={t('post.addComment')}
              className="flex-1 bg-white border border-linkedin-border rounded-full px-3 py-1.5 text-xs focus:outline-none focus:border-linkedin-blue-light"
            />
            <button
              type="submit"
              disabled={submitting || !commentText.trim()}
              className="text-xs text-linkedin-blue-light font-semibold disabled:opacity-40"
            >
              {t('common.send')}
            </button>
          </form>
        </div>
      )}
    </article>
  )
}

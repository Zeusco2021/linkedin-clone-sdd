import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { postApi } from '../../api/postApi'

const REACTIONS = [
  { type: 'LIKE',       emoji: '👍', label: 'Like' },
  { type: 'CELEBRATE',  emoji: '👏', label: 'Celebrate' },
  { type: 'SUPPORT',    emoji: '🤝', label: 'Support' },
  { type: 'LOVE',       emoji: '❤️', label: 'Love' },
  { type: 'INSIGHTFUL', emoji: '💡', label: 'Insightful' },
  { type: 'FUNNY',      emoji: '😄', label: 'Funny' },
]

interface Props {
  postId: number
  reactionCount: number
  commentCount: number
  onCommentClick: () => void
}

export default function ReactionBar({ postId, reactionCount, commentCount, onCommentClick }: Props) {
  const { t } = useTranslation()
  const [count, setCount] = useState(reactionCount)
  const [showPicker, setShowPicker] = useState(false)
  const [userReaction, setUserReaction] = useState<string | null>(null)

  const handleReact = async (type: string) => {
    setShowPicker(false)
    const prev = userReaction
    const delta = prev === type ? -1 : prev ? 0 : 1
    setUserReaction(prev === type ? null : type)
    setCount(c => c + delta)
    try {
      await postApi.addReaction(postId, type)
    } catch {
      setUserReaction(prev)
      setCount(c => c - delta)
    }
  }

  const currentEmoji = REACTIONS.find(r => r.type === userReaction)?.emoji ?? '👍'

  return (
    <div className="flex items-center gap-1 pt-1 border-t border-linkedin-border mt-2">
      {/* Reaction button with picker */}
      <div className="relative">
        <button
          onMouseEnter={() => setShowPicker(true)}
          onMouseLeave={() => setShowPicker(false)}
          onClick={() => handleReact(userReaction ?? 'LIKE')}
          className={`flex items-center gap-1.5 px-3 py-1.5 rounded text-xs font-semibold hover:bg-gray-100 transition-colors
            ${userReaction ? 'text-linkedin-blue-light' : 'text-linkedin-text-secondary'}`}
        >
          <span>{currentEmoji}</span>
          <span>{userReaction ? REACTIONS.find(r => r.type === userReaction)?.label : t('post.like')}</span>
        </button>

        {showPicker && (
          <div
            onMouseEnter={() => setShowPicker(true)}
            onMouseLeave={() => setShowPicker(false)}
            className="absolute bottom-full left-0 mb-1 flex gap-1 bg-white rounded-full shadow-lg border border-linkedin-border px-2 py-1 z-10"
          >
            {REACTIONS.map(r => (
              <button
                key={r.type}
                onClick={() => handleReact(r.type)}
                title={r.label}
                className="text-xl hover:scale-125 transition-transform"
              >
                {r.emoji}
              </button>
            ))}
          </div>
        )}
      </div>

      {/* Comment button */}
      <button
        onClick={onCommentClick}
        className="flex items-center gap-1.5 px-3 py-1.5 rounded text-xs font-semibold text-linkedin-text-secondary hover:bg-gray-100"
      >
        <CommentIcon className="h-4 w-4" />
        {t('post.comment')}
      </button>

      {/* Counts */}
      <div className="ml-auto flex items-center gap-3 text-xs text-linkedin-text-secondary">
        {count > 0 && <span>{count} {t('post.reactions')}</span>}
        {commentCount > 0 && <span>{commentCount} {t('post.comments')}</span>}
      </div>
    </div>
  )
}

function CommentIcon({ className }: { className?: string }) {
  return (
    <svg className={className} fill="none" stroke="currentColor" viewBox="0 0 24 24">
      <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M8 12h.01M12 12h.01M16 12h.01M21 12c0 4.418-4.03 8-9 8a9.863 9.863 0 01-4.255-.949L3 20l1.395-3.72C3.512 15.042 3 13.574 3 12c0-4.418 4.03-8 9-8s9 3.582 9 8z" />
    </svg>
  )
}

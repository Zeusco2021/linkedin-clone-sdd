import { useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useAppSelector } from '../../store/hooks'
import { postApi, type Post } from '../../api/postApi'
import { mediaApi } from '../../api/mediaApi'
import Avatar from '../ui/Avatar'
import LoadingSpinner from '../ui/LoadingSpinner'

interface Props {
  onCreated: (post: Post) => void
}

const ALLOWED_TYPES = ['image/jpeg', 'image/png', 'image/gif', 'image/webp', 'video/mp4', 'video/webm']
const MAX_IMAGE_BYTES = 10 * 1024 * 1024  // 10 MB
const MAX_VIDEO_BYTES = 100 * 1024 * 1024 // 100 MB

export default function CreatePostModal({ onCreated }: Props) {
  const { t } = useTranslation()
  const user = useAppSelector(s => s.auth.user)
  const fileInputRef = useRef<HTMLInputElement>(null)
  const [open, setOpen] = useState(false)
  const [content, setContent] = useState('')
  const [visibility, setVisibility] = useState('PUBLIC')
  const [loading, setLoading] = useState(false)
  const [mediaFile, setMediaFile] = useState<File | null>(null)
  const [mediaPreview, setMediaPreview] = useState<string | null>(null)
  const [mediaError, setMediaError] = useState<string | null>(null)

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0]
    if (!file) return
    setMediaError(null)

    if (!ALLOWED_TYPES.includes(file.type)) {
      setMediaError(t('post.invalidFileType'))
      return
    }
    const maxBytes = file.type.startsWith('video/') ? MAX_VIDEO_BYTES : MAX_IMAGE_BYTES
    if (file.size > maxBytes) {
      setMediaError(t('post.fileTooLarge'))
      return
    }

    setMediaFile(file)
    setMediaPreview(URL.createObjectURL(file))
  }

  const handleRemoveMedia = () => {
    setMediaFile(null)
    if (mediaPreview) URL.revokeObjectURL(mediaPreview)
    setMediaPreview(null)
    setMediaError(null)
    if (fileInputRef.current) fileInputRef.current.value = ''
  }

  const handleClose = () => {
    handleRemoveMedia()
    setContent('')
    setOpen(false)
  }

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!content.trim()) return
    setLoading(true)
    try {
      let mediaUrl: string | undefined
      if (mediaFile) {
        const { cdnUrl } = await mediaApi.uploadFile(mediaFile)
        mediaUrl = cdnUrl
      }
      const idempotencyKey = `${user?.userId}-${Date.now()}`
      const post = await postApi.createPost(
        { content: content.trim(), visibility, mediaUrl },
        idempotencyKey,
      )
      onCreated(post)
      handleClose()
    } finally {
      setLoading(false)
    }
  }

  return (
    <>
      {/* Trigger card */}
      <div className="bg-white rounded-lg border border-linkedin-border p-4 flex items-center gap-3">
        <Avatar src={undefined} name={user?.email} size="md" />
        <button
          onClick={() => setOpen(true)}
          className="flex-1 text-left border border-linkedin-border rounded-full px-4 py-2.5 text-sm text-linkedin-text-secondary hover:bg-gray-50"
        >
          {t('post.startPost')}
        </button>
      </div>

      {/* Modal */}
      {open && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 px-4">
          <div className="bg-white rounded-lg shadow-xl w-full max-w-lg">
            <div className="flex items-center justify-between px-5 py-4 border-b border-linkedin-border">
              <h2 className="font-semibold text-linkedin-text">{t('post.createPost')}</h2>
              <button
                onClick={handleClose}
                className="text-linkedin-text-secondary hover:text-linkedin-text text-xl leading-none"
              >
                ×
              </button>
            </div>

            <form onSubmit={handleSubmit} className="p-5">
              <div className="flex items-center gap-3 mb-4">
                <Avatar src={undefined} name={user?.email} size="md" />
                <div>
                  <p className="text-sm font-semibold text-linkedin-text">{user?.email?.split('@')[0]}</p>
                  <select
                    value={visibility}
                    onChange={e => setVisibility(e.target.value)}
                    className="text-xs border border-linkedin-border rounded px-2 py-0.5 mt-0.5 focus:outline-none"
                  >
                    <option value="PUBLIC">{t('post.visibilityPublic')}</option>
                    <option value="CONNECTIONS">{t('post.visibilityConnections')}</option>
                  </select>
                </div>
              </div>

              <textarea
                autoFocus
                value={content}
                onChange={e => setContent(e.target.value)}
                placeholder={t('post.whatsOnYourMind')}
                rows={5}
                className="w-full text-sm text-linkedin-text resize-none focus:outline-none placeholder-linkedin-text-secondary"
              />

              {/* Media preview */}
              {mediaPreview && (
                <div className="relative mt-3 rounded-lg overflow-hidden border border-linkedin-border">
                  {mediaFile?.type.startsWith('video/') ? (
                    <video src={mediaPreview} controls className="w-full max-h-48 object-contain bg-black" />
                  ) : (
                    <img src={mediaPreview} alt="preview" className="w-full max-h-48 object-contain" />
                  )}
                  <button
                    type="button"
                    onClick={handleRemoveMedia}
                    className="absolute top-2 right-2 bg-black/60 text-white rounded-full w-6 h-6 flex items-center justify-center text-sm hover:bg-black/80"
                  >
                    ×
                  </button>
                </div>
              )}

              {mediaError && (
                <p className="text-xs text-red-600 mt-2">{mediaError}</p>
              )}

              <div className="flex items-center justify-between mt-4 pt-3 border-t border-linkedin-border">
                {/* Media upload button */}
                <div>
                  <input
                    ref={fileInputRef}
                    type="file"
                    accept={ALLOWED_TYPES.join(',')}
                    onChange={handleFileChange}
                    className="hidden"
                    id="post-media-input"
                  />
                  <label
                    htmlFor="post-media-input"
                    className="cursor-pointer flex items-center gap-1.5 text-xs text-linkedin-text-secondary hover:text-linkedin-blue-light transition-colors"
                  >
                    <svg className="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                      <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2}
                        d="M4 16l4.586-4.586a2 2 0 012.828 0L16 16m-2-2l1.586-1.586a2 2 0 012.828 0L20 14m-6-6h.01M6 20h12a2 2 0 002-2V6a2 2 0 00-2-2H6a2 2 0 00-2 2v12a2 2 0 002 2z" />
                    </svg>
                    {t('post.addMedia')}
                  </label>
                </div>

                <button
                  type="submit"
                  disabled={loading || !content.trim()}
                  className="bg-linkedin-blue-light text-white rounded-full px-5 py-1.5 text-sm font-semibold hover:bg-linkedin-blue disabled:opacity-50 flex items-center gap-2"
                >
                  {loading ? <LoadingSpinner size="sm" /> : t('post.publish')}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </>
  )
}

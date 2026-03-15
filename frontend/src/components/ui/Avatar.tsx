import clsx from 'clsx'

interface Props {
  src?: string | null
  name?: string
  size?: 'xs' | 'sm' | 'md' | 'lg' | 'xl'
  className?: string
}

const sizes = { xs: 'h-6 w-6 text-xs', sm: 'h-8 w-8 text-sm', md: 'h-10 w-10 text-base',
                lg: 'h-14 w-14 text-lg', xl: 'h-20 w-20 text-2xl' }

function initials(name?: string) {
  if (!name) return '?'
  return name.split(' ').slice(0, 2).map(n => n[0]).join('').toUpperCase()
}

export default function Avatar({ src, name, size = 'md', className }: Props) {
  if (src) {
    return (
      <img
        src={src}
        alt={name ?? 'avatar'}
        className={clsx('avatar flex-shrink-0', sizes[size], className)}
      />
    )
  }
  return (
    <div
      className={clsx(
        'avatar flex-shrink-0 flex items-center justify-center bg-linkedin-blue text-white font-semibold',
        sizes[size], className,
      )}
    >
      {initials(name)}
    </div>
  )
}

export default function UserAvatar({ src, name = 'U', size = 40, className = '', style = {} }) {
  const initial = (name || 'U').trim().charAt(0).toUpperCase() || 'U';
  const dim = `${size}px`;

  if (src) {
    return (
      <img
        src={src}
        alt={`${name || 'User'} avatar`}
        className={className}
        style={{
          width: dim,
          height: dim,
          minWidth: dim,
          borderRadius: '9999px',
          objectFit: 'cover',
          border: '2px solid var(--border-color)',
          background: 'var(--bg-muted)',
          ...style,
        }}
      />
    );
  }

  return (
    <div
      className={className}
      style={{
        width: dim,
        height: dim,
        minWidth: dim,
        borderRadius: '9999px',
        display: 'inline-flex',
        alignItems: 'center',
        justifyContent: 'center',
        fontWeight: 700,
        fontSize: `${Math.max(12, Math.round(size * 0.42))}px`,
        background: 'var(--brand-soft)',
        color: 'var(--brand-primary)',
        ...style,
      }}
    >
      {initial}
    </div>
  );
}

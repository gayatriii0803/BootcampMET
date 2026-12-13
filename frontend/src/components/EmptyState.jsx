export default function EmptyState({ icon: Icon, title, description, action }) {
  return (
    <div className="card empty-state">
      {Icon && (
        <div className="empty-icon">
          <Icon size={24} />
        </div>
      )}
      <h3>{title}</h3>
      {description && <p className="text-muted">{description}</p>}
      {action && <div style={{ marginTop: '14px' }}>{action}</div>}
    </div>
  );
}

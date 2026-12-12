export function ServiceSelector({ services, selectedServiceId, onSelect }) {
  return (
    <section className="booking-section" aria-labelledby="service-step-heading">
      <div className="section-heading">
        <span className="step-pill">Step 1</span>
        <div>
          <h2 id="service-step-heading">Choose a service &amp; specialist</h2>
          <p>Select the consultation type that fits your visit.</p>
        </div>
      </div>

      <div className="service-grid" role="radiogroup" aria-label="Services">
        {services.map((service) => {
          const isSelected = service.id === selectedServiceId
          return (
            <button
              key={service.id}
              type="button"
              role="radio"
              aria-checked={isSelected}
              className={`service-card ${isSelected ? 'is-selected' : ''}`}
              onClick={() => onSelect(service.id)}
            >
              <div className="service-card-top">
                <span className="service-name">{service.name}</span>
                <span className="service-price">${service.price}</span>
              </div>
              <p className="service-specialist">
                {service.specialist} · <span>{service.role}</span>
              </p>
              <p className="service-description">{service.description}</p>
              <div className="service-meta">
                <span className="duration-tag">{service.duration} min</span>
              </div>
            </button>
          )
        })}
      </div>
    </section>
  )
}

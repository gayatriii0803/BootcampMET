import { useId } from 'react';
import { QRCodeSVG } from 'qrcode.react';
import {
  CalendarPlus,
  CheckCircle2,
  Clock,
  Download,
  FileText,
  MapPin,
  Printer,
  ShieldCheck,
  User,
  Users,
  Video,
  ExternalLink,
  X,
} from 'lucide-react';
import StatusBadge from './StatusBadge';
import { downloadAppointmentIcs } from '../utils/calendarExport';
import { downloadAppointmentReceiptPdfApi } from '../api/appointmentApi';

const STATUS_BADGE_COLORS = {
  BOOKED: { bg: '#dcebff', text: '#0a76d8' },
  CHECKED_IN: { bg: '#dcfce7', text: '#166534' },
  WAITING: { bg: '#fef3c7', text: '#92400e' },
  SERVING: { bg: '#dcfce7', text: '#15803d' },
  IN_PROGRESS: { bg: '#fef3c7', text: '#92400e' },
  COMPLETED: { bg: '#dcfce7', text: '#166534' },
  CANCELLED: { bg: '#fee2e2', text: '#991b1b' },
  NO_SHOW: { bg: '#fee2e2', text: '#991b1b' },
};

function drawWrappedText(ctx, text, x, y, maxWidth, lineHeight, maxLines = 2) {
  const words = String(text || '').split(/\s+/);
  let line = '';
  let drawn = 0;
  for (let i = 0; i < words.length; i++) {
    const testLine = line ? `${line} ${words[i]}` : words[i];
    if (ctx.measureText(testLine).width > maxWidth && line) {
      ctx.fillText(line, x, y + drawn * lineHeight);
      drawn++;
      line = words[i];
      if (drawn >= maxLines) return;
    } else {
      line = testLine;
    }
  }
  if (line && drawn < maxLines) {
    ctx.fillText(line, x, y + drawn * lineHeight);
  }
}

export function downloadDigitalPassPng(appointment, svgElementId) {
  if (!appointment) return;
  const svg = document.getElementById(svgElementId);
  if (!svg) return;

  const serializer = new XMLSerializer();
  const svgStr = serializer.serializeToString(svg);
  const blob = new Blob([svgStr], { type: 'image/svg+xml;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const qrImg = new Image();

  qrImg.onload = () => {
    const width = 920;
    const height = 500;
    const canvas = document.createElement('canvas');
    canvas.width = width;
    canvas.height = height;
    const ctx = canvas.getContext('2d');

    // Outer white card background
    ctx.fillStyle = '#ffffff';
    ctx.fillRect(0, 0, width, height);

    // Card border & top accent bar
    ctx.strokeStyle = '#cbd5e1';
    ctx.lineWidth = 2;
    ctx.strokeRect(12, 12, width - 24, height - 24);
    ctx.fillStyle = '#0a76d8';
    ctx.fillRect(12, 12, width - 24, 10);

    // Eyebrow & Provider header
    ctx.fillStyle = '#0a76d8';
    ctx.font = 'bold 15px Inter, Segoe UI, Arial, sans-serif';
    ctx.fillText('QUEUEFLOW • DIGITAL APPOINTMENT PASS', 42, 56);

    ctx.fillStyle = '#0f172a';
    ctx.font = 'bold 28px Inter, Segoe UI, Arial, sans-serif';
    ctx.fillText(appointment.providerName || 'Service Provider', 42, 92);

    ctx.fillStyle = '#475569';
    ctx.font = '16px Inter, Segoe UI, Arial, sans-serif';
    const specLine = [appointment.specialization, appointment.departmentOrCategory]
      .filter(Boolean)
      .join(' • ');
    ctx.fillText(specLine, 42, 118);

    // Token & Status on top-right
    const tokenLabel =
      appointment.tokenCode ||
      (appointment.tokenNumber != null
        ? `A${String(appointment.tokenNumber).padStart(3, '0')}`
        : 'A000');

    ctx.fillStyle = '#64748b';
    ctx.font = 'bold 13px Inter, Segoe UI, Arial, sans-serif';
    ctx.textAlign = 'right';
    ctx.fillText('QUEUE TOKEN', width - 42, 54);

    ctx.fillStyle = '#0a76d8';
    ctx.font = 'bold 34px Inter, Segoe UI, Arial, sans-serif';
    ctx.fillText(tokenLabel, width - 42, 92);

    const statusKey = appointment.status || 'BOOKED';
    const colors = STATUS_BADGE_COLORS[statusKey] || STATUS_BADGE_COLORS.BOOKED;
    const statusText = statusKey.replace('_', ' ');
    ctx.font = 'bold 13px Inter, Segoe UI, Arial, sans-serif';
    const badgeW = Math.max(96, ctx.measureText(statusText).width + 24);
    ctx.fillStyle = colors.bg;
    ctx.fillRect(width - 42 - badgeW, 104, badgeW, 26);
    ctx.fillStyle = colors.text;
    ctx.fillText(statusText, width - 54, 122);
    ctx.textAlign = 'left';

    // Divider line
    ctx.strokeStyle = '#e2e8f0';
    ctx.lineWidth = 1.5;
    ctx.beginPath();
    ctx.moveTo(42, 144);
    ctx.lineTo(width - 42, 144);
    ctx.stroke();

    // Left Column: Booking Details Only
    const drawField = (label, value, x, y, maxW = 265) => {
      ctx.fillStyle = '#64748b';
      ctx.font = 'bold 13px Inter, Segoe UI, Arial, sans-serif';
      ctx.fillText(label.toUpperCase(), x, y);
      ctx.fillStyle = '#0f172a';
      ctx.font = 'bold 18px Inter, Segoe UI, Arial, sans-serif';
      drawWrappedText(ctx, value || '-', x, y + 24, maxW, 22, 2);
    };

    drawField('Booking Reference', appointment.bookingReference, 42, 184, 260);
    const visitorText = appointment.patientName
      ? `${appointment.patientName}${appointment.patientRelationship ? ` (${appointment.patientRelationship})` : ''}`
      : appointment.customerName;
    drawField(appointment.patientName ? 'Visitor / Patient' : 'Customer Name', visitorText, 326, 184, 270);

    const scheduleStr = `${appointment.slotDate || ''}  •  ${
      appointment.startTime?.slice(0, 5) || ''
    } – ${appointment.endTime?.slice(0, 5) || ''}`;
    drawField('Date & Time Slot', scheduleStr, 42, 268, 260);
    const locLabel = appointment.visitMode === 'VIRTUAL' ? 'Visit Mode' : 'Location';
    const locVal =
      appointment.visitMode === 'VIRTUAL'
        ? 'Video Consultation (Online)'
        : appointment.clinicOrLocation || 'Main Center';
    drawField(locLabel, locVal, 326, 268, 270);

    if (appointment.reason) {
      drawField('Visit Notes', appointment.reason, 42, 352, 540);
    } else {
      drawField('Booking Status', statusText, 42, 352, 260);
    }

    // Right Column: Framed Scannable QR Code (with clean white quiet zone)
    const qrBoxX = width - 290;
    const qrBoxY = 166;
    const qrBoxSize = 248;
    ctx.fillStyle = '#ffffff';
    ctx.fillRect(qrBoxX, qrBoxY, qrBoxSize, qrBoxSize + 34);
    ctx.strokeStyle = '#cbd5e1';
    ctx.lineWidth = 1.5;
    ctx.strokeRect(qrBoxX, qrBoxY, qrBoxSize, qrBoxSize + 34);

    ctx.drawImage(qrImg, qrBoxX + 18, qrBoxY + 14, qrBoxSize - 36, qrBoxSize - 36);

    ctx.fillStyle = '#64748b';
    ctx.font = '13px Inter, Segoe UI, Arial, sans-serif';
    ctx.textAlign = 'center';
    ctx.fillText('Scan at Check-In Counter', qrBoxX + qrBoxSize / 2, qrBoxY + qrBoxSize + 18);
    ctx.textAlign = 'left';

    // Footer timestamp note
    ctx.fillStyle = '#94a3b8';
    ctx.font = '12px Inter, Segoe UI, Arial, sans-serif';
    ctx.fillText(
      'QueueFlow Smart Appointment & Queue Management • Official Booking Pass',
      42,
      height - 32
    );

    URL.revokeObjectURL(url);
    const pngUrl = canvas.toDataURL('image/png');
    const a = document.createElement('a');
    a.href = pngUrl;
    a.download = `QueueFlow-PASS-${appointment.bookingReference || 'APPOINTMENT'}.png`;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
  };

  qrImg.src = url;
}

export function DigitalPassCard({
  appointment,
  statusBanner = '',
  showCalendarButton = true,
  compact = false,
}) {
  const uid = useId().replace(/:/g, '');
  const svgId = `qr-svg-${appointment?.id || uid}`;

  if (!appointment) return null;

  const qrValue =
    appointment.qrCodePayload ||
    (appointment.qrToken ? `T9QR:${appointment.qrToken}` : appointment.bookingReference);
  const tokenLabel =
    appointment.tokenCode ||
    (appointment.tokenNumber != null
      ? `A${String(appointment.tokenNumber).padStart(3, '0')}`
      : 'A000');

  return (
    <div className={`digital-pass-card ${compact ? 'digital-pass-compact' : ''}`}>
      {statusBanner && (
        <div className="alert alert-success" style={{ marginBottom: '14px' }}>
          <CheckCircle2 size={16} />
          <span>{statusBanner}</span>
        </div>
      )}

      <div className="digital-pass-header">
        <div>
          <div className="digital-pass-eyebrow">
            <ShieldCheck size={14} /> DIGITAL APPOINTMENT PASS
          </div>
          <h3 style={{ marginTop: '4px' }}>{appointment.providerName}</h3>
          <p className="text-muted" style={{ fontSize: '0.84rem' }}>
            {appointment.specialization}
            {appointment.departmentOrCategory ? ` • ${appointment.departmentOrCategory}` : ''}
          </p>
        </div>
        <div className="digital-pass-token-box">
          <span className="mini-label">Queue Token</span>
          <strong className="digital-pass-token">{tokenLabel}</strong>
          <StatusBadge status={appointment.status} />
        </div>
      </div>

      <div className="digital-pass-body">
        <div className="digital-pass-grid">
          <div>
            <span className="stat-label">Booking Reference</span>
            <p>
              <span className="ref-chip">{appointment.bookingReference}</span>
            </p>
          </div>
          <div>
            <span className="stat-label">{appointment.patientName ? 'Visitor / Dependent' : 'Customer'}</span>
            <p className="meta-row">
              {appointment.patientName ? <Users size={14} /> : <User size={14} />}{' '}
              <strong>
                {appointment.patientName || appointment.customerName}
                {appointment.patientRelationship ? ` (${appointment.patientRelationship})` : ''}
              </strong>
            </p>
          </div>
          <div>
            <span className="stat-label">Date & Time</span>
            <p className="meta-row">
              <Clock size={14} /> {appointment.slotDate} • {appointment.startTime?.slice(0, 5)} –{' '}
              {appointment.endTime?.slice(0, 5)}
            </p>
          </div>
          <div>
            <span className="stat-label">
              {appointment.visitMode === 'VIRTUAL' ? 'Visit Mode' : 'Location'}
            </span>
            <p className="meta-row">
              {appointment.visitMode === 'VIRTUAL' ? (
                <>
                  <Video size={14} /> <strong>Video Consultation</strong>
                </>
              ) : (
                <>
                  <MapPin size={14} /> {appointment.clinicOrLocation || 'Main Center'}
                </>
              )}
            </p>
          </div>
          {appointment.reason && (
            <div style={{ gridColumn: '1 / -1' }}>
              <span className="stat-label">Visit Notes</span>
              <p className="meta-row">
                <FileText size={14} /> {appointment.reason}
              </p>
            </div>
          )}
        </div>

        <div className="qr-box">
          <QRCodeSVG id={svgId} value={qrValue} size={compact ? 116 : 140} level="M" />
          <span className="text-muted" style={{ fontSize: '0.72rem', marginTop: '6px' }}>
            Secure QR Pass (No PII)
          </span>
        </div>
      </div>

      <div className="digital-pass-actions no-print">
        <button
          type="button"
          className="btn btn-primary btn-sm"
          onClick={() => downloadDigitalPassPng(appointment, svgId)}
        >
          <Download size={14} /> Download Pass (PNG)
        </button>
        {appointment.visitMode === 'VIRTUAL' &&
          appointment.meetingUrl &&
          appointment.status !== 'CANCELLED' &&
          appointment.status !== 'COMPLETED' && (
            <a
              href={appointment.meetingUrl}
              target="_blank"
              rel="noopener noreferrer"
              className="btn btn-success btn-sm"
            >
              <Video size={14} /> Join Video Visit <ExternalLink size={12} />
            </a>
          )}
        <button
          type="button"
          className="btn btn-soft-primary btn-sm"
          onClick={() => downloadAppointmentReceiptPdfApi(appointment.id, appointment.bookingReference)}
        >
          <FileText size={14} /> PDF Receipt
        </button>
        <button type="button" className="btn btn-outline btn-sm" onClick={() => window.print()}>
          <Printer size={14} /> Print Pass
        </button>
        {showCalendarButton && (
          <button
            type="button"
            className="btn btn-outline btn-sm"
            onClick={() => downloadAppointmentIcs(appointment)}
          >
            <CalendarPlus size={14} /> .ics Calendar
          </button>
        )}
      </div>
    </div>
  );
}

export default function DigitalPassModal({
  appointment,
  statusBanner = '',
  onClose,
}) {
  if (!appointment) return null;

  return (
    <div className="modal-backdrop">
      <div className="modal-card" style={{ maxWidth: '660px' }}>
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            marginBottom: '12px',
          }}
        >
          <h3 className="edoc-panel-title">Appointment Digital Pass</h3>
          <button type="button" className="btn btn-outline btn-sm no-print" onClick={onClose}>
            <X size={15} /> Close
          </button>
        </div>

        <DigitalPassCard appointment={appointment} statusBanner={statusBanner} />
      </div>
    </div>
  );
}

import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  MessageSquare,
  Send,
  Mic,
  MicOff,
  CheckCircle2,
  AlertCircle,
  CalendarCheck2,
  Calendar,
  Clock,
  Star,
  User,
  Volume2,
  VolumeX,
} from 'lucide-react';
import DashboardLayout from '../../components/DashboardLayout';
import DigitalPassModal from '../../components/DigitalPassModal';
import { customerNavItems } from '../../components/navConfig';
import {
  confirmChatbotActionApi,
  sendChatbotMessageApi,
  sendVoiceCommandApi,
} from '../../api/chatbotApi';

const QUICK_PROMPTS = [
  'I need an appointment tomorrow after 5 PM with the least waiting time',
  'Find cardiologist tomorrow',
  'Book an appointment with Dr. Sharma tomorrow at 11 AM',
  'How many people are ahead of me?',
  'Show my upcoming appointments',
  'Reschedule my appointment to tomorrow at 3 PM',
  'Cancel my appointment',
  'How does waitlist work?',
];

export default function AssistantPage() {
  const [messages, setMessages] = useState([
    {
      id: 'welcome',
      role: 'assistant',
      reply:
        'Hello! Ask me to find doctors, check open slots, track your live queue wait time, or book/reschedule/cancel by voice or chat. Every booking, reschedule, or cancellation always asks for your explicit confirmation first.',
    },
  ]);
  const [input, setInput] = useState('');
  const [listening, setListening] = useState(false);
  const [sending, setSending] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [confirmedAppt, setConfirmedAppt] = useState(null);
  const [speechNotice, setSpeechNotice] = useState('');
  const [speakReplies, setSpeakReplies] = useState(true);
  const [error, setError] = useState('');
  const recognitionRef = useRef(null);

  const speechSupported =
    typeof window !== 'undefined' &&
    Boolean(window.SpeechRecognition || window.webkitSpeechRecognition);

  useEffect(() => {
    return () => {
      if (recognitionRef.current) {
        try {
          recognitionRef.current.stop();
        } catch {
          // ignore
        }
      }
    };
  }, []);

  const submitQuery = async (text, viaVoice = false) => {
    const clean = (text || '').trim();
    if (!clean || sending) return;

    setError('');
    setMessages((prev) => [
      ...prev,
      { id: `u-${Date.now()}`, role: 'user', text: clean, viaVoice },
    ]);
    setInput('');
    setSending(true);

    try {
      const res = viaVoice
        ? await sendVoiceCommandApi(clean)
        : await sendChatbotMessageApi(clean, 'TEXT');
      setMessages((prev) => [
        ...prev,
        {
          id: `a-${Date.now()}`,
          role: 'assistant',
          ...res.data,
        },
      ]);
      if (speakReplies && (viaVoice || res.data?.spokenReply) && 'speechSynthesis' in window) {
        try {
          window.speechSynthesis.cancel();
          window.speechSynthesis.speak(
            new SpeechSynthesisUtterance(res.data?.spokenReply || res.data?.reply)
          );
        } catch {
          // ignore
        }
      }
    } catch (err) {
      const msg =
        err.response?.data?.message ||
        'Assistant service is temporarily unavailable. Please try again.';
      setError(msg);
      setMessages((prev) => [
        ...prev,
        { id: `err-${Date.now()}`, role: 'assistant', reply: msg },
      ]);
    } finally {
      setSending(false);
    }
  };

  const handleToggleVoice = () => {
    if (!speechSupported) {
      setSpeechNotice(
        'Browser speech recognition is unavailable here. Type your voice command below (e.g., "Book appointment tomorrow at 11 AM") and press Send.'
      );
      return;
    }

    if (listening && recognitionRef.current) {
      recognitionRef.current.stop();
      setListening(false);
      return;
    }

    setError('');
    setSpeechNotice('Listening... Speak a command such as "Book an appointment with Dr. Sharma tomorrow at 11 AM".');
    const SpeechRec = window.SpeechRecognition || window.webkitSpeechRecognition;
    const rec = new SpeechRec();
    rec.lang = 'en-US';
    rec.interimResults = false;
    rec.maxAlternatives = 1;

    rec.onresult = (event) => {
      const transcript = event.results?.[0]?.[0]?.transcript || '';
      setListening(false);
      setSpeechNotice(transcript ? `Heard voice command: "${transcript}"` : '');
      if (transcript.trim()) {
        submitQuery(transcript.trim(), true);
      }
    };

    rec.onerror = (ev) => {
      setListening(false);
      setSpeechNotice(`Voice capture stopped (${ev.error}). You can still type commands manually below.`);
    };

    rec.onend = () => {
      setListening(false);
    };

    recognitionRef.current = rec;
    setListening(true);
    rec.start();
  };

  const handleConfirmPending = async (pendingAction, overrideSlotId = null) => {
    if (!pendingAction || confirming) return;
    setConfirming(true);
    setError('');
    try {
      const payload = {
        actionType: pendingAction.actionType,
        slotId: overrideSlotId || pendingAction.slotId,
        appointmentId: pendingAction.appointmentId,
        newTimeSlotId:
          pendingAction.actionType === 'RESCHEDULE'
            ? overrideSlotId || pendingAction.newTimeSlotId
            : pendingAction.newTimeSlotId,
      };
      const res = await confirmChatbotActionApi(payload);
      const appt = res.data;
      setMessages((prev) => [
        ...prev,
        {
          id: `conf-${Date.now()}`,
          role: 'assistant',
          reply: `Confirmed! Reference ${appt.bookingReference} (${appt.tokenCode || ''}) with ${appt.providerName} on ${appt.slotDate} at ${appt.startTime?.slice(0, 5)} is now ${appt.status}.`,
        },
      ]);
      if (appt.status === 'BOOKED') {
        setConfirmedAppt(appt);
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Could not execute confirmed action');
    } finally {
      setConfirming(false);
    }
  };

  return (
    <DashboardLayout
      title="Voice & Quick Booking Desk"
      subtitle="Search doctors, check your queue wait time, or confirm bookings by voice or text"
      navItems={customerNavItems}
    >
      <div className="card" style={{ marginBottom: '16px' }}>
        <div className="table-header-bar" style={{ marginBottom: '10px' }}>
          <div>
            <h3 className="edoc-panel-title">
              <CalendarCheck2 size={16} style={{ verticalAlign: 'middle', marginRight: '6px', color: 'var(--brand-primary)' }} />
              Voice & Quick Commands
            </h3>
            <p className="edoc-panel-sub">
              Click a quick prompt or press the microphone to speak an appointment request
            </p>
          </div>
          <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
            <button
              type="button"
              className={`btn btn-sm ${speakReplies ? 'btn-outline' : 'btn-soft-primary'}`}
              onClick={() => setSpeakReplies((v) => !v)}
            >
              {speakReplies ? <Volume2 size={14} /> : <VolumeX size={14} />}
              {speakReplies ? 'Voice Reply On' : 'Voice Reply Off'}
            </button>
            <button
              type="button"
              className={`btn btn-sm ${listening ? 'btn-danger-outline' : 'btn-primary'}`}
              onClick={handleToggleVoice}
            >
              {listening ? <MicOff size={14} /> : <Mic size={14} />}
              {listening ? 'Stop Listening' : 'Voice Command'}
            </button>
          </div>
        </div>

        {speechNotice && (
          <div className="alert alert-success" style={{ marginBottom: '10px' }}>
            <Mic size={15} />
            <span>{speechNotice}</span>
          </div>
        )}

        <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
          {QUICK_PROMPTS.map((q) => (
            <button
              key={q}
              type="button"
              className="btn btn-outline btn-sm"
              style={{ fontSize: '0.78rem' }}
              onClick={() => submitQuery(q, false)}
              disabled={sending}
            >
              {q}
            </button>
          ))}
        </div>
      </div>

      {error && (
        <div className="alert alert-danger" style={{ marginBottom: '14px' }}>
          <AlertCircle size={16} />
          <span>{error}</span>
        </div>
      )}

      <div className="card" style={{ display: 'flex', flexDirection: 'column', gap: '14px' }}>
        <div style={{ display: 'flex', flexDirection: 'column', gap: '12px', maxHeight: '520px', overflowY: 'auto', paddingRight: '4px' }}>
          {messages.map((m) => (
            <div
              key={m.id}
              style={{
                alignSelf: m.role === 'user' ? 'flex-end' : 'flex-start',
                maxWidth: '88%',
                background: m.role === 'user' ? 'var(--brand-primary)' : 'var(--bg-muted)',
                color: m.role === 'user' ? '#ffffff' : 'var(--text-primary)',
                border: m.role === 'user' ? 'none' : '1px solid var(--border-color)',
                borderRadius: '12px',
                padding: '12px 14px',
              }}
            >
              <div style={{ display: 'flex', alignItems: 'center', gap: '6px', marginBottom: '4px', fontSize: '0.76rem', opacity: 0.85 }}>
                {m.role === 'user' ? <User size={13} /> : <MessageSquare size={13} />}
                <strong>{m.role === 'user' ? (m.viaVoice ? 'You (Voice)' : 'You') : 'QueueFlow Desk'}</strong>
              </div>

              <div style={{ whiteSpace: 'pre-line', fontSize: '0.9rem', lineHeight: 1.5 }}>
                {m.role === 'user' ? m.text : m.reply}
              </div>

              {/* Parsed NLP entities strip */}
              {m.parsedEntities &&
                (m.parsedEntities.providerName ||
                  m.parsedEntities.department ||
                  m.parsedEntities.date ||
                  m.parsedEntities.time ||
                  m.parsedEntities.bookingReference) && (
                  <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap', marginTop: '8px' }}>
                    {m.parsedEntities.providerName && (
                      <span className="badge badge-brand">Provider: {m.parsedEntities.providerName}</span>
                    )}
                    {m.parsedEntities.department && (
                      <span className="badge badge-brand">Dept: {m.parsedEntities.department}</span>
                    )}
                    {m.parsedEntities.date && (
                      <span className="badge badge-success">Date: {m.parsedEntities.date}</span>
                    )}
                    {m.parsedEntities.time && (
                      <span className="badge badge-success">
                        Time: {String(m.parsedEntities.time).slice(0, 5)}
                      </span>
                    )}
                    {m.parsedEntities.bookingReference && (
                      <span className="ref-chip">{m.parsedEntities.bookingReference}</span>
                    )}
                  </div>
                )}

              {/* Matched Providers */}
              {m.providers?.length > 0 && (
                <div style={{ display: 'flex', flexDirection: 'column', gap: '6px', marginTop: '10px' }}>
                  {m.providers.map((p) => (
                    <div
                      key={p.id}
                      style={{
                        background: 'var(--bg-surface)',
                        border: '1px solid var(--border-color)',
                        borderRadius: '8px',
                        padding: '8px 10px',
                        display: 'flex',
                        justifyContent: 'space-between',
                        alignItems: 'center',
                        gap: '10px',
                      }}
                    >
                      <div>
                        <strong>{p.fullName}</strong> — {p.specialization}
                        <div className="text-muted" style={{ fontSize: '0.78rem' }}>
                          {p.availableSlotCount} open slots • <Star size={11} style={{ color: '#eab308' }} />{' '}
                          {p.reviewCount > 0 ? `${p.averageRating} (${p.reviewCount})` : 'New'}
                        </div>
                      </div>
                      <Link to={`/customer/providers/${p.id}/slots`} className="btn btn-soft-primary btn-sm">
                        View Slots
                      </Link>
                    </div>
                  ))}
                </div>
              )}

              {/* Matched Slots with Confirmation or Direct Pick */}
              {m.slots?.length > 0 && (
                <div style={{ display: 'flex', flexDirection: 'column', gap: '6px', marginTop: '10px' }}>
                  {m.slots.map((s) => (
                    <div
                      key={s.slotId}
                      style={{
                        background: 'var(--bg-surface)',
                        border: '1px solid var(--border-color)',
                        borderRadius: '8px',
                        padding: '8px 10px',
                        display: 'flex',
                        justifyContent: 'space-between',
                        alignItems: 'center',
                        gap: '10px',
                        flexWrap: 'wrap',
                      }}
                    >
                      <div style={{ fontSize: '0.84rem' }}>
                        <strong>{s.providerName}</strong> ({s.specialization})
                        <div className="text-muted" style={{ fontSize: '0.78rem' }}>
                          <Calendar size={11} /> {s.slotDate} • <Clock size={11} />{' '}
                          {s.startTime?.slice(0, 5)} – {s.endTime?.slice(0, 5)}
                        </div>
                      </div>
                      {m.pendingAction?.actionType === 'RESCHEDULE' ? (
                        <button
                          type="button"
                          className="btn btn-primary btn-sm"
                          disabled={confirming}
                          onClick={() => handleConfirmPending(m.pendingAction, s.slotId)}
                        >
                          Confirm Move Here
                        </button>
                      ) : (
                        <button
                          type="button"
                          className="btn btn-primary btn-sm"
                          disabled={confirming}
                          onClick={() =>
                            handleConfirmPending(
                              { actionType: 'BOOK', slotId: s.slotId },
                              s.slotId
                            )
                          }
                        >
                          Confirm & Book
                        </button>
                      )}
                    </div>
                  ))}
                </div>
              )}

              {/* Pending Confirmation Banner */}
              {m.requiresConfirmation && m.pendingAction && (
                <div
                  style={{
                    marginTop: '10px',
                    padding: '10px 12px',
                    background: '#eff6ff',
                    border: '1px solid #bfdbfe',
                    borderRadius: '8px',
                  }}
                >
                  <div style={{ fontSize: '0.84rem', fontWeight: 700, marginBottom: '6px' }}>
                    {m.pendingAction.confirmationPrompt || 'Explicit Confirmation Required'}
                  </div>
                  <div style={{ fontSize: '0.82rem', marginBottom: '8px' }}>
                    {m.pendingAction.summary}
                  </div>
                  <button
                    type="button"
                    className="btn btn-success btn-sm"
                    disabled={confirming}
                    onClick={() => handleConfirmPending(m.pendingAction)}
                  >
                    <CheckCircle2 size={14} />{' '}
                    {confirming ? 'Processing...' : `Confirm ${m.pendingAction.actionType}`}
                  </button>
                </div>
              )}
            </div>
          ))}
        </div>

        <form
          onSubmit={(e) => {
            e.preventDefault();
            submitQuery(input, false);
          }}
          style={{ display: 'flex', gap: '8px', borderTop: '1px solid #e2e8f0', paddingTop: '12px' }}
        >
          <input
            type="text"
            className="compact-input"
            style={{ flex: 1 }}
            placeholder='Ask anything or type a voice command (e.g. "Book Dr. Sharma tomorrow at 11 AM")...'
            value={input}
            onChange={(e) => setInput(e.target.value)}
          />
          <button
            type="button"
            className={`btn btn-sm ${listening ? 'btn-danger-outline' : 'btn-outline'}`}
            onClick={handleToggleVoice}
            title="Speak Voice Command"
          >
            {listening ? <MicOff size={15} /> : <Mic size={15} />}
          </button>
          <button type="submit" className="btn btn-primary btn-sm" disabled={sending || !input.trim()}>
            <Send size={14} /> {sending ? 'Thinking...' : 'Send'}
          </button>
        </form>
      </div>

      {confirmedAppt && (
        <DigitalPassModal
          appointment={confirmedAppt}
          statusBanner="Confirmed via Smart Assistant! Your QR pass and PDF receipt are ready."
          onClose={() => setConfirmedAppt(null)}
        />
      )}
    </DashboardLayout>
  );
}

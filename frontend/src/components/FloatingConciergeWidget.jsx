import { useEffect, useRef, useState } from 'react';
import {
  MessageSquare,
  X,
  Send,
  Mic,
  MicOff,
  Volume2,
  VolumeX,
  CheckCircle2,
  AlertCircle,
} from 'lucide-react';
import {
  confirmChatbotActionApi,
  sendChatbotMessageApi,
  sendVoiceCommandApi,
} from '../api/chatbotApi';

const QUICK_CHIPS = [
  'Tomorrow after 5 PM least wait',
  'How many people are ahead of me?',
  'Find the earliest available appointment',
  'My upcoming appointments',
];

export default function FloatingConciergeWidget() {
  const [open, setOpen] = useState(false);
  const [messages, setMessages] = useState([
    {
      id: 'init',
      role: 'assistant',
      reply: 'Hello! I am your QueueFlow Concierge & Voice Receptionist. Ask me for low-wait slots, live queue status, or speak to book with confirmation.',
    },
  ]);
  const [input, setInput] = useState('');
  const [sending, setSending] = useState(false);
  const [listening, setListening] = useState(false);
  const [speakReplies, setSpeakReplies] = useState(false);
  const [confirming, setConfirming] = useState(false);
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

  const speakText = (txt) => {
    if (!speakReplies || !txt || typeof window === 'undefined' || !('speechSynthesis' in window)) return;
    try {
      window.speechSynthesis.cancel();
      window.speechSynthesis.speak(new SpeechSynthesisUtterance(txt));
    } catch {
      // ignore
    }
  };

  const submitQuery = async (text, viaVoice = false) => {
    const clean = (text || '').trim();
    if (!clean || sending) return;
    setError('');
    setMessages((prev) => [...prev, { id: `u-${Date.now()}`, role: 'user', text: clean, viaVoice }]);
    setInput('');
    setSending(true);
    try {
      const res = viaVoice
        ? await sendVoiceCommandApi(clean)
        : await sendChatbotMessageApi(clean, 'TEXT');
      const data = res.data;
      setMessages((prev) => [...prev, { id: `a-${Date.now()}`, role: 'assistant', ...data }]);
      speakText(data?.spokenReply || data?.reply);
    } catch (err) {
      const msg = err.response?.data?.message || 'Concierge unavailable right now.';
      setError(msg);
      setMessages((prev) => [...prev, { id: `err-${Date.now()}`, role: 'assistant', reply: msg }]);
    } finally {
      setSending(false);
    }
  };

  const handleToggleMic = () => {
    if (!speechSupported) {
      setError('Speech recognition is not supported in this browser. Type your request below.');
      return;
    }
    if (listening && recognitionRef.current) {
      recognitionRef.current.stop();
      setListening(false);
      return;
    }
    setError('');
    const SpeechRec = window.SpeechRecognition || window.webkitSpeechRecognition;
    const rec = new SpeechRec();
    rec.lang = 'en-US';
    rec.interimResults = false;
    rec.onresult = (e) => {
      const transcript = e.results?.[0]?.[0]?.transcript || '';
      setListening(false);
      if (transcript.trim()) submitQuery(transcript.trim(), true);
    };
    rec.onerror = () => setListening(false);
    rec.onend = () => setListening(false);
    recognitionRef.current = rec;
    setListening(true);
    rec.start();
  };

  const handleConfirm = async (pendingAction, slotId = null) => {
    if (!pendingAction || confirming) return;
    setConfirming(true);
    setError('');
    try {
      const res = await confirmChatbotActionApi({
        actionType: pendingAction.actionType,
        slotId: slotId || pendingAction.slotId,
        appointmentId: pendingAction.appointmentId,
        newTimeSlotId:
          pendingAction.actionType === 'RESCHEDULE'
            ? slotId || pendingAction.newTimeSlotId
            : pendingAction.newTimeSlotId,
      });
      const appt = res.data;
      const doneMsg = `Confirmed ${appt.bookingReference} (${appt.tokenCode || ''}) with ${appt.providerName} on ${appt.slotDate} at ${appt.startTime?.slice(0, 5)} [${appt.status}].`;
      setMessages((prev) => [...prev, { id: `ok-${Date.now()}`, role: 'assistant', reply: doneMsg }]);
      speakText(doneMsg);
    } catch (err) {
      setError(err.response?.data?.message || 'Could not confirm action');
    } finally {
      setConfirming(false);
    }
  };

  return (
    <div style={{ position: 'fixed', right: '22px', bottom: '22px', zIndex: 90 }}>
      {open && (
        <div
          className="card"
          style={{
            width: 'min(380px, calc(100vw - 32px))',
            height: '500px',
            display: 'flex',
            flexDirection: 'column',
            padding: '0',
            overflow: 'hidden',
            marginBottom: '12px',
            boxShadow: '0 18px 42px rgba(15, 23, 42, 0.18)',
            border: '1px solid var(--border-color)',
          }}
        >
          <div
            style={{
              background: '#0a76d8',
              color: '#ffffff',
              padding: '12px 14px',
              display: 'flex',
              justifyContent: 'space-between',
              alignItems: 'center',
            }}
          >
            <div>
              <div style={{ fontWeight: 700, fontSize: '0.94rem' }}>QueueFlow Concierge</div>
              <div style={{ fontSize: '0.74rem', opacity: 0.9 }}>Voice Receptionist & Slot Desk</div>
            </div>
            <div style={{ display: 'flex', gap: '6px', alignItems: 'center' }}>
              <button
                type="button"
                onClick={() => setSpeakReplies((v) => !v)}
                title={speakReplies ? 'Mute spoken replies' : 'Speak replies aloud'}
                style={{
                  background: 'rgba(255,255,255,0.18)',
                  color: '#fff',
                  border: 'none',
                  borderRadius: '8px',
                  padding: '6px',
                  cursor: 'pointer',
                }}
              >
                {speakReplies ? <Volume2 size={15} /> : <VolumeX size={15} />}
              </button>
              <button
                type="button"
                onClick={() => setOpen(false)}
                aria-label="Close concierge"
                style={{
                  background: 'rgba(255,255,255,0.18)',
                  color: '#fff',
                  border: 'none',
                  borderRadius: '8px',
                  padding: '6px',
                  cursor: 'pointer',
                }}
              >
                <X size={15} />
              </button>
            </div>
          </div>

          <div
            style={{
              padding: '8px 10px',
              borderBottom: '1px solid var(--border-color)',
              display: 'flex',
              gap: '6px',
              overflowX: 'auto',
              background: 'var(--bg-muted)',
            }}
          >
            {QUICK_CHIPS.map((c) => (
              <button
                key={c}
                type="button"
                className="btn btn-outline btn-xs"
                style={{ whiteSpace: 'nowrap', fontSize: '0.73rem' }}
                onClick={() => submitQuery(c)}
              >
                {c}
              </button>
            ))}
          </div>

          <div style={{ flex: 1, overflowY: 'auto', padding: '12px', display: 'flex', flexDirection: 'column', gap: '10px' }}>
            {messages.map((m) => (
              <div
                key={m.id}
                style={{
                  alignSelf: m.role === 'user' ? 'flex-end' : 'flex-start',
                  maxWidth: '88%',
                  background: m.role === 'user' ? 'var(--brand-primary)' : 'var(--bg-muted)',
                  color: m.role === 'user' ? '#ffffff' : 'var(--text-primary)',
                  padding: '9px 11px',
                  borderRadius: '10px',
                  fontSize: '0.83rem',
                  whiteSpace: 'pre-line',
                }}
              >
                <div>{m.role === 'user' ? m.text : m.reply}</div>

                {m.slots?.length > 0 && (
                  <div style={{ marginTop: '8px', display: 'flex', flexDirection: 'column', gap: '6px' }}>
                    {m.slots.slice(0, 3).map((s) => (
                      <div
                        key={s.slotId}
                        style={{
                          background: 'var(--bg-surface)',
                          color: 'var(--text-primary)',
                          padding: '7px 9px',
                          borderRadius: '8px',
                          border: '1px solid var(--border-color)',
                          fontSize: '0.78rem',
                        }}
                      >
                        <strong>{s.providerName}</strong> • {s.slotDate} {s.startTime?.slice(0, 5)}
                        <div className="text-muted">{s.explanation}</div>
                        <button
                          type="button"
                          className="btn btn-primary btn-xs"
                          style={{ marginTop: '4px' }}
                          disabled={confirming}
                          onClick={() =>
                            handleConfirm({ actionType: 'BOOK', slotId: s.slotId }, s.slotId)
                          }
                        >
                          <CheckCircle2 size={12} /> Confirm Slot
                        </button>
                      </div>
                    ))}
                  </div>
                )}

                {m.requiresConfirmation && m.pendingAction && !m.slots?.length && (
                  <button
                    type="button"
                    className="btn btn-primary btn-xs"
                    style={{ marginTop: '8px' }}
                    disabled={confirming}
                    onClick={() => handleConfirm(m.pendingAction)}
                  >
                    <CheckCircle2 size={12} /> Confirm {m.pendingAction.actionType}
                  </button>
                )}
              </div>
            ))}
            {sending && <div className="text-muted" style={{ fontSize: '0.8rem' }}>Checking live schedules...</div>}
            {error && (
              <div className="alert alert-danger" style={{ fontSize: '0.78rem', padding: '8px' }}>
                <AlertCircle size={14} /> <span>{error}</span>
              </div>
            )}
          </div>

          <form
            onSubmit={(e) => {
              e.preventDefault();
              submitQuery(input, false);
            }}
            style={{
              padding: '10px',
              borderTop: '1px solid var(--border-color)',
              display: 'flex',
              gap: '6px',
              background: 'var(--bg-surface)',
            }}
          >
            <button
              type="button"
              className={`btn btn-sm ${listening ? 'btn-danger-outline' : 'btn-outline'}`}
              onClick={handleToggleMic}
              title="Voice Command"
            >
              {listening ? <MicOff size={15} /> : <Mic size={15} />}
            </button>
            <input
              type="text"
              value={input}
              onChange={(e) => setInput(e.target.value)}
              placeholder="Ask about slots, wait time, cancel..."
              style={{
                flex: 1,
                padding: '7px 10px',
                border: '1px solid var(--border-color)',
                borderRadius: '8px',
                fontSize: '0.84rem',
              }}
            />
            <button type="submit" className="btn btn-primary btn-sm" disabled={sending || !input.trim()}>
              <Send size={14} />
            </button>
          </form>
        </div>
      )}

      <button
        type="button"
        className="btn btn-primary"
        onClick={() => setOpen((o) => !o)}
        style={{
          borderRadius: '999px',
          padding: '12px 18px',
          boxShadow: '0 10px 26px rgba(10, 118, 216, 0.35)',
        }}
      >
        <MessageSquare size={18} />
        <span>{open ? 'Hide Concierge' : 'QueueFlow Desk'}</span>
      </button>
    </div>
  );
}

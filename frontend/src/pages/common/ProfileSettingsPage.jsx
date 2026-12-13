import { useEffect, useState } from 'react';
import { CheckCircle2, AlertCircle, User, Lock, BellRing, Camera, Trash2, Users, Plus, Pencil } from 'lucide-react';
import DashboardLayout from '../../components/DashboardLayout';
import UserAvatar from '../../components/UserAvatar';
import {
  adminNavItems,
  customerNavItems,
  providerNavItems,
} from '../../components/navConfig';
import { useAuth } from '../../context/AuthContext';
import { changePasswordApi, updateProfileApi } from '../../api/authApi';
import {
  createDependentApi,
  deleteDependentApi,
  getMyDependentsApi,
  updateDependentApi,
} from '../../api/dependentApi';

export default function ProfileSettingsPage() {
  const { user, refreshUser } = useAuth();
  const [profileForm, setProfileForm] = useState({
    fullName: user?.fullName || '',
    phone: user?.phone || '',
    emailNotificationsEnabled: user?.emailNotificationsEnabled !== false,
    smsNotificationsEnabled: user?.smsNotificationsEnabled !== false,
    remindersEnabled: user?.remindersEnabled !== false,
    profileImageUrl: user?.profileImageUrl || '',
    removeProfileImage: false,
  });
  const [pwForm, setPwForm] = useState({
    currentPassword: '',
    newPassword: '',
  });
  const [savingProfile, setSavingProfile] = useState(false);
  const [savingPw, setSavingPw] = useState(false);
  const [dependents, setDependents] = useState([]);
  const [editingDepId, setEditingDepId] = useState(null);
  const [depForm, setDepForm] = useState({
    fullName: '',
    relationship: 'Child',
    age: '',
    phone: '',
    notes: '',
  });
  const [savingDep, setSavingDep] = useState(false);
  const [success, setSuccess] = useState('');
  const [error, setError] = useState('');

  const loadDependents = async () => {
    if (user?.role !== 'CUSTOMER') return;
    try {
      const res = await getMyDependentsApi();
      setDependents(res.data || []);
    } catch {
      // ignore if unavailable
    }
  };

  useEffect(() => {
    loadDependents();
  }, [user?.id, user?.role]);

  useEffect(() => {
    if (!user) return;
    setProfileForm((prev) => ({
      ...prev,
      fullName: user.fullName || prev.fullName || '',
      phone: user.phone || '',
      emailNotificationsEnabled: user.emailNotificationsEnabled !== false,
      smsNotificationsEnabled: user.smsNotificationsEnabled !== false,
      remindersEnabled: user.remindersEnabled !== false,
      profileImageUrl: user.profileImageUrl || '',
      removeProfileImage: false,
    }));
  }, [user]);

  const persistProfilePayload = async (nextPayload, okMsg) => {
    setSavingProfile(true);
    setSuccess('');
    setError('');
    try {
      const res = await updateProfileApi(nextPayload);
      if (refreshUser) refreshUser(res.data);
      setProfileForm((prev) => ({
        ...prev,
        ...nextPayload,
        profileImageUrl: res.data?.profileImageUrl || '',
        removeProfileImage: false,
      }));
      setSuccess(okMsg);
    } catch (err) {
      setError(
        err.response?.data?.message ||
          'Failed to save profile photo. If you just updated the backend, restart mvn spring-boot:run.'
      );
    } finally {
      setSavingProfile(false);
    }
  };

  const handleImageUpload = (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    if (!file.type.startsWith('image/')) {
      setError('Please select a valid image file (PNG, JPG, WEBP).');
      return;
    }
    setError('');
    setSuccess('');
    const reader = new FileReader();
    reader.onload = () => {
      const rawUrl = typeof reader.result === 'string' ? reader.result : '';
      if (!rawUrl) {
        setError('Could not read selected image file.');
        return;
      }
      const img = new Image();
      img.onload = () => {
        const maxDim = 240;
        const scale = Math.min(1, maxDim / Math.max(img.width, img.height));
        const canvas = document.createElement('canvas');
        canvas.width = Math.max(1, Math.round(img.width * scale));
        canvas.height = Math.max(1, Math.round(img.height * scale));
        const ctx = canvas.getContext('2d');
        ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
        const compressed = canvas.toDataURL('image/jpeg', 0.82);
        const nextPayload = {
          ...profileForm,
          fullName: (profileForm.fullName || user?.fullName || '').trim(),
          profileImageUrl: compressed,
          removeProfileImage: false,
        };
        setProfileForm(nextPayload);
        persistProfilePayload(nextPayload, 'Profile photo uploaded and saved!');
      };
      img.onerror = () => {
        if (rawUrl.length <= 550000) {
          const nextPayload = {
            ...profileForm,
            fullName: (profileForm.fullName || user?.fullName || '').trim(),
            profileImageUrl: rawUrl,
            removeProfileImage: false,
          };
          setProfileForm(nextPayload);
          persistProfilePayload(nextPayload, 'Profile photo uploaded and saved!');
        } else {
          setError('Could not process selected image file. Please choose a smaller PNG/JPG image.');
        }
      };
      img.src = rawUrl;
    };
    reader.readAsDataURL(file);
  };

  const handleRemovePhoto = () => {
    const nextPayload = {
      ...profileForm,
      fullName: (profileForm.fullName || user?.fullName || '').trim(),
      profileImageUrl: '',
      removeProfileImage: true,
    };
    setProfileForm(nextPayload);
    persistProfilePayload(nextPayload, 'Profile photo removed.');
  };

  const handleSaveDependent = async (e) => {
    e.preventDefault();
    setSavingDep(true);
    setSuccess('');
    setError('');
    const payload = {
      fullName: depForm.fullName.trim(),
      relationship: depForm.relationship.trim(),
      age: depForm.age !== '' ? Number(depForm.age) : null,
      phone: depForm.phone.trim() || null,
      notes: depForm.notes.trim() || null,
    };
    try {
      if (editingDepId) {
        await updateDependentApi(editingDepId, payload);
        setSuccess('Family member profile updated!');
      } else {
        await createDependentApi(payload);
        setSuccess('Family member profile added!');
      }
      setEditingDepId(null);
      setDepForm({ fullName: '', relationship: 'Child', age: '', phone: '', notes: '' });
      await loadDependents();
    } catch (err) {
      setError(err.response?.data?.message || 'Could not save family member profile');
    } finally {
      setSavingDep(false);
    }
  };

  const handleEditDependent = (dep) => {
    setEditingDepId(dep.id);
    setDepForm({
      fullName: dep.fullName || '',
      relationship: dep.relationship || 'Child',
      age: dep.age != null ? String(dep.age) : '',
      phone: dep.phone || '',
      notes: dep.notes || '',
    });
  };

  const handleDeleteDependent = async (dep) => {
    setError('');
    setSuccess('');
    try {
      await deleteDependentApi(dep.id);
      setSuccess(`Removed ${dep.fullName} from saved family profiles.`);
      if (editingDepId === dep.id) {
        setEditingDepId(null);
        setDepForm({ fullName: '', relationship: 'Child', age: '', phone: '', notes: '' });
      }
      await loadDependents();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to delete family member profile');
    }
  };

  const navItems =
    user?.role === 'PROVIDER'
      ? providerNavItems
      : user?.role === 'ADMIN'
      ? adminNavItems
      : customerNavItems;

  const handleProfileSubmit = async (e) => {
    e.preventDefault();
    await persistProfilePayload(
      profileForm,
      'Profile updated! Avatar, SMS & Email alerts will use your updated details.'
    );
  };

  const handlePasswordSubmit = async (e) => {
    e.preventDefault();
    setSavingPw(true);
    setSuccess('');
    setError('');
    try {
      await changePasswordApi(pwForm);
      setPwForm({ currentPassword: '', newPassword: '' });
      setSuccess('Password changed successfully.');
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to change password');
    } finally {
      setSavingPw(false);
    }
  };

  return (
    <DashboardLayout
      title="Profile & Security Settings"
      subtitle="Update your name, mobile number for SMS alerts, and account password"
      navItems={navItems}
    >
      {success && (
        <div className="alert alert-success">
          <CheckCircle2 size={16} />
          <span>{success}</span>
        </div>
      )}
      {error && (
        <div className="alert alert-danger">
          <AlertCircle size={16} />
          <span>{error}</span>
        </div>
      )}

      <div className="edoc-split-grid" style={{ marginTop: 0 }}>
        <div className="card">
          <h3 className="edoc-panel-title">
            <User size={18} style={{ verticalAlign: 'middle', marginRight: '6px' }} />
            Personal Information
          </h3>
          <p className="edoc-panel-sub" style={{ marginBottom: '16px' }}>
            Registered Email: <strong>{user?.email}</strong>
          </p>

          <form onSubmit={handleProfileSubmit} className="form-stack">
            <div
              style={{
                display: 'flex',
                alignItems: 'center',
                gap: '16px',
                padding: '12px 14px',
                borderRadius: '10px',
                border: '1px solid var(--border-color)',
                background: 'var(--bg-muted)',
                flexWrap: 'wrap',
              }}
            >
              <UserAvatar
                src={profileForm.removeProfileImage ? '' : profileForm.profileImageUrl}
                name={profileForm.fullName || user?.fullName}
                size={68}
              />
              <div style={{ flex: 1, minWidth: '180px' }}>
                <div style={{ fontWeight: 600, fontSize: '0.88rem' }}>
                  Profile Photo (Optional — {user?.role})
                </div>
                <p className="text-muted" style={{ fontSize: '0.78rem', marginTop: '2px', marginBottom: '8px' }}>
                  Upload a photo or paste an image URL, then click Save Profile.
                </p>
                <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', alignItems: 'center' }}>
                  <label className="btn btn-outline btn-sm" style={{ cursor: 'pointer', marginBottom: 0 }}>
                    <Camera size={14} /> Choose Image
                    <input
                      type="file"
                      accept="image/*"
                      onChange={handleImageUpload}
                      style={{ display: 'none' }}
                    />
                  </label>
                  {profileForm.profileImageUrl && !profileForm.removeProfileImage && (
                    <button
                      type="button"
                      className="btn btn-danger-outline btn-sm"
                      disabled={savingProfile}
                      onClick={handleRemovePhoto}
                    >
                      <Trash2 size={14} /> Remove
                    </button>
                  )}
                </div>
              </div>
            </div>

            <div className="form-group">
              <label>Or Profile Image URL (Optional)</label>
              <input
                type="url"
                value={
                  profileForm.profileImageUrl?.startsWith('data:')
                    ? ''
                    : profileForm.profileImageUrl || ''
                }
                onChange={(e) =>
                  setProfileForm({
                    ...profileForm,
                    profileImageUrl: e.target.value,
                    removeProfileImage: false,
                  })
                }
                placeholder="https://example.com/photo.jpg"
              />
            </div>

            <div className="form-group">
              <label>Full Name</label>
              <input
                type="text"
                value={profileForm.fullName}
                onChange={(e) => setProfileForm({ ...profileForm, fullName: e.target.value })}
                required
              />
            </div>

            <div className="form-group">
              <label>Mobile Number (for SMS Alerts)</label>
              <input
                type="text"
                value={profileForm.phone}
                onChange={(e) => setProfileForm({ ...profileForm, phone: e.target.value })}
                placeholder="e.g. 9876543210 or +919876543210"
              />
            </div>

            <div
              style={{
                padding: '12px 14px',
                borderRadius: '10px',
                border: '1px solid var(--border-color)',
                background: 'var(--bg-muted)',
              }}
            >
              <div style={{ fontWeight: 600, fontSize: '0.88rem', marginBottom: '8px', display: 'flex', alignItems: 'center', gap: '6px' }}>
                <BellRing size={15} /> Notification Channel Preferences
              </div>
              <div style={{ display: 'flex', flexDirection: 'column', gap: '8px', fontSize: '0.85rem' }}>
                <label className="checkbox-inline">
                  <input
                    type="checkbox"
                    checked={profileForm.emailNotificationsEnabled}
                    onChange={(e) =>
                      setProfileForm({ ...profileForm, emailNotificationsEnabled: e.target.checked })
                    }
                  />
                  <span>Email Confirmations, Tickets & Receipts</span>
                </label>
                <label className="checkbox-inline">
                  <input
                    type="checkbox"
                    checked={profileForm.smsNotificationsEnabled}
                    onChange={(e) =>
                      setProfileForm({ ...profileForm, smsNotificationsEnabled: e.target.checked })
                    }
                  />
                  <span>SMS Queue & Booking Alerts</span>
                </label>
                <label className="checkbox-inline">
                  <input
                    type="checkbox"
                    checked={profileForm.remindersEnabled}
                    onChange={(e) =>
                      setProfileForm({ ...profileForm, remindersEnabled: e.target.checked })
                    }
                  />
                  <span>Automated 24h & 2h Upcoming Appointment Reminders</span>
                </label>
              </div>
            </div>

            <div>
              <button type="submit" className="btn btn-primary" disabled={savingProfile}>
                {savingProfile ? 'Saving...' : 'Save Profile'}
              </button>
            </div>
          </form>
        </div>

        <div className="card">
          <h3 className="edoc-panel-title">
            <Lock size={18} style={{ verticalAlign: 'middle', marginRight: '6px' }} />
            Change Password
          </h3>
          <p className="edoc-panel-sub" style={{ marginBottom: '16px' }}>
            Keep your account secure with a strong password (minimum 6 characters).
          </p>

          <form onSubmit={handlePasswordSubmit} className="form-stack">
            <div className="form-group">
              <label>Current Password</label>
              <input
                type="password"
                value={pwForm.currentPassword}
                onChange={(e) => setPwForm({ ...pwForm, currentPassword: e.target.value })}
                required
              />
            </div>

            <div className="form-group">
              <label>New Password</label>
              <input
                type="password"
                minLength={6}
                value={pwForm.newPassword}
                onChange={(e) => setPwForm({ ...pwForm, newPassword: e.target.value })}
                required
              />
            </div>

            <div>
              <button type="submit" className="btn btn-primary" disabled={savingPw}>
                {savingPw ? 'Updating...' : 'Update Password'}
              </button>
            </div>
          </form>
        </div>
      </div>

      {user?.role === 'CUSTOMER' && (
        <div className="card" style={{ marginTop: '20px' }}>
          <h3 className="edoc-panel-title">
            <Users size={18} style={{ verticalAlign: 'middle', marginRight: '6px' }} />
            Family &amp; Dependent Profiles
          </h3>
          <p className="edoc-panel-sub" style={{ marginBottom: '16px' }}>
            Save family members once so you can quickly book appointments &amp; digital queue passes for them.
          </p>

          <form onSubmit={handleSaveDependent} className="form-stack" style={{ marginBottom: '20px' }}>
            <div className="form-row-2">
              <div className="form-group">
                <label>Family Member Name</label>
                <input
                  type="text"
                  value={depForm.fullName}
                  onChange={(e) => setDepForm({ ...depForm, fullName: e.target.value })}
                  placeholder="e.g. Aarav Jr. or Sunita Sharma"
                  required
                />
              </div>
              <div className="form-group">
                <label>Relationship</label>
                <select
                  value={depForm.relationship}
                  onChange={(e) => setDepForm({ ...depForm, relationship: e.target.value })}
                >
                  <option value="Child">Child</option>
                  <option value="Parent">Parent</option>
                  <option value="Spouse">Spouse</option>
                  <option value="Sibling">Sibling</option>
                  <option value="Relative">Relative</option>
                  <option value="Other">Other</option>
                </select>
              </div>
            </div>

            <div className="form-row-2">
              <div className="form-group">
                <label>Age (Optional)</label>
                <input
                  type="number"
                  min={0}
                  max={125}
                  value={depForm.age}
                  onChange={(e) => setDepForm({ ...depForm, age: e.target.value })}
                  placeholder="e.g. 8"
                />
              </div>
              <div className="form-group">
                <label>Phone (Optional)</label>
                <input
                  type="text"
                  value={depForm.phone}
                  onChange={(e) => setDepForm({ ...depForm, phone: e.target.value })}
                  placeholder="Optional contact number"
                />
              </div>
            </div>

            <div className="form-group">
              <label>Medical / Visit Notes (Optional)</label>
              <input
                type="text"
                maxLength={500}
                value={depForm.notes}
                onChange={(e) => setDepForm({ ...depForm, notes: e.target.value })}
                placeholder="e.g. Allergies, wheel-chair assistance, preferred language"
              />
            </div>

            <div style={{ display: 'flex', gap: '10px' }}>
              <button type="submit" className="btn btn-primary btn-sm" disabled={savingDep}>
                <Plus size={14} /> {editingDepId ? 'Update Member' : 'Add Family Member'}
              </button>
              {editingDepId && (
                <button
                  type="button"
                  className="btn btn-outline btn-sm"
                  onClick={() => {
                    setEditingDepId(null);
                    setDepForm({ fullName: '', relationship: 'Child', age: '', phone: '', notes: '' });
                  }}
                >
                  Cancel Edit
                </button>
              )}
            </div>
          </form>

          {dependents.length === 0 ? (
            <p className="text-muted">No saved family members yet.</p>
          ) : (
            <div className="table-wrap">
              <table className="data-table edoc-table">
                <thead>
                  <tr>
                    <th>Name</th>
                    <th>Relationship</th>
                    <th>Age</th>
                    <th>Notes</th>
                    <th style={{ textAlign: 'right' }}>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {dependents.map((d) => (
                    <tr key={d.id}>
                      <td><strong>{d.fullName}</strong></td>
                      <td><span className="badge badge-brand">{d.relationship}</span></td>
                      <td>{d.age != null ? d.age : '—'}</td>
                      <td className="text-muted">{d.notes || d.phone || '—'}</td>
                      <td style={{ textAlign: 'right' }}>
                        <div className="action-group">
                          <button
                            type="button"
                            className="btn btn-outline btn-sm"
                            onClick={() => handleEditDependent(d)}
                          >
                            <Pencil size={13} /> Edit
                          </button>
                          <button
                            type="button"
                            className="btn btn-danger-outline btn-sm"
                            onClick={() => handleDeleteDependent(d)}
                          >
                            <Trash2 size={13} /> Remove
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </DashboardLayout>
  );
}

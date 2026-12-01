import { useState, type InputHTMLAttributes, type SubmitEvent } from 'react';
import { Link, useNavigate } from 'react-router';
import { ApiBridge } from '../bridge/api_bridge';
import PageTitle from '../components/PageTitle';
import useUsernameCheck from '../hooks/useUsernameCheck';
import { validate_email, validate_password, validate_username, type ValidationError } from '../utils/validation';

type FieldProps = InputHTMLAttributes<HTMLInputElement> & { id: string, error: ValidationError };

function Field({ id, error, ...input }: FieldProps) {
  const errorId = `${id}-error`;
  return (
    <div>
      <input {...input} id={id} className="input" aria-invalid={error !== null} aria-describedby={error ? errorId : undefined} />
      {error && <p id={errorId} role="alert" className="mt-1 text-sm text-danger">{error}</p>}
    </div>
  );
}

export default function Signup() {
  const navigate = useNavigate();
  const [username, setUsername] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  // a field shows its error once it has been edited, or after a submit attempt
  const [edited, setEdited] = useState({ username: false, email: false, password: false });
  const [formError, setFormError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const usernameTaken = useUsernameCheck(username);

  const errors = {
    username: validate_username(username),
    email: validate_email(email),
    password: validate_password(password),
  };

  function edit(field: keyof typeof edited, setValue: (value: string) => void, value: string) {
    setValue(value);
    setEdited((current) => ({ ...current, [field]: true }));
    setFormError(null);
  }

  async function submit(e: SubmitEvent) {
    e.preventDefault();
    setEdited({ username: true, email: true, password: true });
    setFormError(null);
    if(errors.username || errors.email || errors.password) return;

    setBusy(true);
    try {
      const res = await ApiBridge.signup({ username, email: email.trim().toLowerCase(), password });
      if(res instanceof Response) {
        setFormError(res.status === 409 ? await res.text() : 'Something went wrong');
      } else {
        navigate('/connect');
      }
    } catch {
      setFormError("Can't reach the server");
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="flex flex-1 items-center justify-center px-6">
      <form onSubmit={submit} noValidate className="w-full max-w-sm space-y-4">
        <PageTitle title="Sign up" />
        <h1 className="text-2xl font-bold">Sign up</h1>
        <Field id="signup-username" placeholder="Username" autoComplete="username"
          value={username} onChange={(e) => edit('username', setUsername, e.target.value)}
          error={edited.username ? errors.username ?? usernameTaken : null} />
        <Field id="signup-email" type="email" placeholder="Email" autoComplete="email"
          value={email} onChange={(e) => edit('email', setEmail, e.target.value)}
          error={edited.email ? errors.email : null} />
        <Field id="signup-password" type="password" placeholder="Password (8+ characters)" autoComplete="new-password"
          value={password} onChange={(e) => edit('password', setPassword, e.target.value)}
          error={edited.password ? errors.password : null} />
        {formError && <p role="alert" className="text-sm text-danger">{formError}</p>}
        <button className="btn-primary w-full" disabled={busy}>{busy ? 'Creating account…' : 'Create account'}</button>
        <p className="text-center text-sm text-muted">
          Have an account? <Link to="/login" className="text-accent hover:underline">Log in</Link>
        </p>
      </form>
    </div>
  );
}

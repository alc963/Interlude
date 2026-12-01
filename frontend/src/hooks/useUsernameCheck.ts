import { useEffect, useState } from 'react';
import { ApiBridge } from '../bridge/api_bridge';
import { validate_username, type ValidationError } from '../utils/validation';

const TYPING_PAUSE_MS = 400;

async function checkUsername(username: string): Promise<ValidationError> {
  const used = await ApiBridge.username_check(username).catch(() => null);
  if(used === null || used instanceof Response) return 'Something went wrong checking the username';
  return used.exists ? 'This Username Already Exists' : null;
}

// asks the server whether a valid username is free, once the user stops typing
export default function useUsernameCheck(username: string): ValidationError {
  const [checked, setChecked] = useState<{ username: string, error: ValidationError } | null>(null);

  useEffect(() => {
    if(validate_username(username)) return;
    let active = true;
    const timer = setTimeout(() => {
      void checkUsername(username).then((error) => {
        if(active) setChecked({ username, error });
      });
    }, TYPING_PAUSE_MS);
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [username]);

  // an answer for an earlier username says nothing about this one
  return checked?.username === username ? checked.error : null;
}

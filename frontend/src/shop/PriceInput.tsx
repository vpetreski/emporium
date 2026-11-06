import { TextInput } from '@mantine/core';
import { useDebouncedCallback } from '@mantine/hooks';
import { useState } from 'react';
import { isMoney } from '../lib/money';

interface PriceInputProps {
  label: string;
  value: string | undefined;
  onCommit: (value: string | undefined) => void;
}

export function PriceInput({ label, value, onCommit }: PriceInputProps) {
  const [text, setText] = useState(value ?? '');
  const commit = useDebouncedCallback((next: string) => {
    if (next.trim() === '') {
      onCommit(undefined);
    } else if (isMoney(next)) {
      onCommit(next.trim());
    }
  }, 400);
  const invalid = text.trim() !== '' && !isMoney(text);

  return (
    <TextInput
      label={label}
      placeholder="0.00"
      inputMode="decimal"
      leftSection="$"
      value={text}
      error={invalid ? 'Use an amount like 19.99' : undefined}
      onChange={(event) => {
        setText(event.currentTarget.value);
        commit(event.currentTarget.value);
      }}
    />
  );
}

import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import SignupPage from '../components/Auth/SignupPage';
import LoginPage from '../components/Auth/LoginPage';
import MessagesPage from '../components/Messages/MessagesPage';
import { authAPI, messagesAPI } from '../services/api';

describe('Auth pages', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('validates password mismatch on SignupPage before calling API', async () => {
    const signupSpy = vi.spyOn(authAPI, 'signup');
    render(<SignupPage onSignup={vi.fn()} switchToLogin={vi.fn()} />);

    fireEvent.change(screen.getByLabelText(/display name/i), { target: { value: 'Alice Doe' } });
    fireEvent.change(screen.getByLabelText(/^username$/i), { target: { value: 'alice' } });
    fireEvent.change(screen.getByLabelText(/email address/i), { target: { value: 'alice@example.com' } });
    fireEvent.change(screen.getByLabelText(/^password$/i), { target: { value: 'password123' } });
    fireEvent.change(screen.getByLabelText(/^confirm password$/i), { target: { value: 'different' } });
    fireEvent.click(screen.getByRole('button', { name: /create account/i }));

    expect(await screen.findByText(/passwords do not match/i)).toBeInTheDocument();
    expect(signupSpy).not.toHaveBeenCalled();
  });

  it('shows backend error message on LoginPage failure', async () => {
    vi.spyOn(authAPI, 'login').mockRejectedValueOnce(new Error('Invalid email or password'));
    render(<LoginPage onLogin={vi.fn()} switchToSignup={vi.fn()} />);

    fireEvent.change(screen.getByLabelText(/email address/i), { target: { value: 'alice@example.com' } });
    fireEvent.change(screen.getByLabelText(/^password$/i), { target: { value: 'wrongpw' } });
    fireEvent.click(screen.getByRole('button', { name: /sign in/i }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid email or password');
  });
});

describe('MessagesPage', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('lists registered users and rolls back optimistic message on failure', async () => {
    vi.spyOn(messagesAPI, 'getConversation').mockResolvedValueOnce([]);
    vi.spyOn(messagesAPI, 'sendMessage').mockRejectedValueOnce(new Error('Recipient unavailable'));

    const currentUser = { id: 1, email: 'alice@example.com', displayName: 'Alice', username: 'alice', avatar: '' };
    const bob = { id: 2, email: 'bob@example.com', displayName: 'Bob Ops', username: 'bob', avatar: '' };

    render(
      <MessagesPage
        currentUser={currentUser}
        users={[currentUser, bob]}
        conversations={{}}
        onConversationsChange={vi.fn()}
      />
    );

    fireEvent.click(screen.getByText('Bob Ops'));
    await screen.findByText(/no messages yet/i);

    fireEvent.change(screen.getByPlaceholderText(/type a message/i), { target: { value: 'Hello Bob' } });
    fireEvent.click(screen.getByRole('button', { name: /send message/i }));

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('Recipient unavailable');
    });
    expect(screen.getByPlaceholderText(/type a message/i)).toHaveValue('Hello Bob');
  });

  it('marks unread incoming messages as read when opening a conversation', async () => {
    const unreadMsg = {
      id: 7,
      senderEmail: 'bob@example.com',
      recipientEmail: 'alice@example.com',
      content: 'Unread ping',
      timestamp: new Date().toISOString(),
      read: false,
    };
    vi.spyOn(messagesAPI, 'getConversation').mockResolvedValueOnce([unreadMsg]);
    const markReadSpy = vi.spyOn(messagesAPI, 'markAsRead').mockResolvedValueOnce({ success: true });
    const onConversationsChange = vi.fn();

    const currentUser = { id: 1, email: 'alice@example.com', displayName: 'Alice', username: 'alice', avatar: '' };
    const bob = { id: 2, email: 'bob@example.com', displayName: 'Bob Ops', username: 'bob', avatar: '' };

    render(
      <MessagesPage
        currentUser={currentUser}
        users={[currentUser, bob]}
        conversations={{ 'bob@example.com': { lastMessage: unreadMsg, unreadCount: 1 } }}
        onConversationsChange={onConversationsChange}
      />
    );

    fireEvent.click(screen.getByText('Bob Ops'));

    await waitFor(() => {
      expect(markReadSpy).toHaveBeenCalledWith(7);
      expect(onConversationsChange).toHaveBeenCalled();
    });
  });
});

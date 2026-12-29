import React, { useState } from 'react';
import { Search, Send, Phone, Video, MoreHorizontal, Smile } from 'lucide-react';
import { messagesAPI } from '../../services/api';

const MessagesPage = ({ currentUser, users, conversations, onConversationsChange }) => {
  const [selectedUser, setSelectedUser] = useState(null);
  const [message, setMessage] = useState('');
  const [searchQuery, setSearchQuery] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [isLoadingMessages, setIsLoadingMessages] = useState(false);
  const [error, setError] = useState('');
  const [conversationMessages, setConversationMessages] = useState([]);

  const conversationList = users
    .filter((user) => user.username !== currentUser.username)
    .map((user) => {
      const summary = conversations[user.username];
      return {
        user,
        lastMessage: summary?.lastMessage || null,
        unreadCount: summary?.unreadCount || 0,
      };
    });

  const filteredConversations = conversationList.filter(
    (conv) =>
      (conv.user.displayName || '').toLowerCase().includes(searchQuery.toLowerCase()) ||
      (conv.user.username || '').toLowerCase().includes(searchQuery.toLowerCase())
  );

  const handleSendMessage = async (e) => {
    e.preventDefault();
    const content = message.trim();
    if (!content || !selectedUser) return;

    setIsLoading(true);
    setError('');

    const tempId = `temp-${Date.now()}`;
    const optimisticMessage = {
      id: tempId,
      senderId: currentUser.id,
      senderUsername: currentUser.username,
      recipientId: selectedUser.id,
      recipientUsername: selectedUser.username,
      content,
      timestamp: new Date().toISOString(),
      read: false,
    };

    setConversationMessages((prev) => [...prev, optimisticMessage]);
    setMessage('');

    try {
      const sentMessage = await messagesAPI.sendMessage({
        recipientUsername: selectedUser.username,
        content,
      });

      setConversationMessages((prev) =>
        prev.map((msg) => (msg.id === tempId ? sentMessage : msg))
      );
      if (onConversationsChange) {
        onConversationsChange();
      }
    } catch (err) {
      setConversationMessages((prev) => prev.filter((msg) => msg.id !== tempId));
      setMessage(content);
      setError(err.message || 'Failed to send message. Please try again.');
    } finally {
      setIsLoading(false);
    }
  };

  const loadConversation = async (user) => {
    setIsLoadingMessages(true);
    setError('');
    try {
      const messages = await messagesAPI.getConversation(user.username);
      const list = Array.isArray(messages) ? messages : [];
      setConversationMessages(list);

      const unreadIncoming = list.filter(
        (m) => !m.read && m.recipientUsername === currentUser.username && m.id != null
      );
      if (unreadIncoming.length > 0) {
        await Promise.allSettled(unreadIncoming.map((m) => messagesAPI.markAsRead(m.id)));
        setConversationMessages((prev) =>
          prev.map((m) => (m.recipientUsername === currentUser.username ? { ...m, read: true } : m))
        );
        if (onConversationsChange) {
          onConversationsChange();
        }
      }
    } catch (err) {
      setError(err.message || 'Failed to load conversation.');
      setConversationMessages([]);
    } finally {
      setIsLoadingMessages(false);
    }
  };

  const handleUserSelect = (user) => {
    setSelectedUser(user);
    loadConversation(user);
  };

  const formatTime = (timestamp) => {
    if (!timestamp) return '';
    const date = new Date(timestamp);
    return Number.isNaN(date.getTime())
      ? ''
      : date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
  };

  return (
    <div className="max-w-6xl mx-auto h-[calc(100vh-8rem)]">
      <div className="bg-white rounded-xl shadow-sm border border-gray-200 h-full flex overflow-hidden">
        {/* Conversations / People List */}
        <div className="w-1/3 border-r border-gray-200 flex flex-col">
          <div className="p-4 border-b border-gray-200">
            <h2 className="text-xl font-bold text-gray-900 mb-4">Messages</h2>
            <div className="relative">
              <Search className="absolute left-3 top-1/2 transform -translate-y-1/2 text-gray-400 w-4 h-4" />
              <input
                type="text"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder="Search users"
                className="w-full pl-9 pr-4 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-purple-500 focus:border-transparent"
              />
            </div>
          </div>

          <div className="flex-1 overflow-y-auto">
            {filteredConversations.length === 0 ? (
              <div className="p-6 text-center text-gray-500 text-sm">
                No users available to message yet.
              </div>
            ) : (
              filteredConversations.map((conversation) => (
                <button
                  key={conversation.user.username}
                  onClick={() => handleUserSelect(conversation.user)}
                  className={`w-full p-4 flex items-center space-x-3 hover:bg-gray-50 transition-colors text-left ${
                    selectedUser?.username === conversation.user.username
                      ? 'bg-purple-50 border-r-2 border-purple-500'
                      : ''
                  }`}
                >
                  <div className="relative">
                    <img
                      src={conversation.user.avatar}
                      alt={conversation.user.displayName}
                      className="w-12 h-12 rounded-full object-cover"
                    />
                    {conversation.unreadCount > 0 && (
                      <div className="absolute -top-1 -right-1 min-w-5 h-5 px-1 bg-purple-600 text-white text-xs rounded-full flex items-center justify-center">
                        {conversation.unreadCount}
                      </div>
                    )}
                  </div>

                  <div className="flex-1 min-w-0">
                    <div className="flex items-center justify-between mb-1">
                      <h3
                        className={`font-medium truncate ${
                          conversation.unreadCount > 0 ? 'text-gray-900' : 'text-gray-700'
                        }`}
                      >
                        {conversation.user.displayName}
                      </h3>
                      <span className="text-xs text-gray-500">
                        {conversation.lastMessage ? formatTime(conversation.lastMessage.timestamp) : ''}
                      </span>
                    </div>
                    <p
                      className={`text-sm truncate ${
                        conversation.unreadCount > 0 ? 'text-gray-900 font-medium' : 'text-gray-500'
                      }`}
                    >
                      {conversation.lastMessage ? conversation.lastMessage.content : 'Start a conversation'}
                    </p>
                  </div>
                </button>
              ))
            )}
          </div>
        </div>

        {/* Chat Area */}
        <div className="flex-1 flex flex-col">
          {selectedUser ? (
            <>
              <div className="p-4 border-b border-gray-200 flex items-center justify-between">
                <div className="flex items-center space-x-3">
                  <img
                    src={selectedUser.avatar}
                    alt={selectedUser.displayName}
                    className="w-10 h-10 rounded-full object-cover"
                  />
                  <div>
                    <h3 className="font-semibold text-gray-900">{selectedUser.displayName}</h3>
                    <p className="text-sm text-gray-500">@{selectedUser.username}</p>
                  </div>
                </div>

                <div className="flex items-center space-x-2">
                  <button
                    type="button"
                    disabled
                    title="Voice calling not implemented"
                    className="p-2 rounded-full opacity-40 cursor-not-allowed"
                  >
                    <Phone className="w-5 h-5 text-gray-600" />
                  </button>
                  <button
                    type="button"
                    disabled
                    title="Video calling not implemented"
                    className="p-2 rounded-full opacity-40 cursor-not-allowed"
                  >
                    <Video className="w-5 h-5 text-gray-600" />
                  </button>
                  <button
                    type="button"
                    className="p-2 hover:bg-gray-100 rounded-full transition-colors"
                  >
                    <MoreHorizontal className="w-5 h-5 text-gray-600" />
                  </button>
                </div>
              </div>

              {error && (
                <div role="alert" className="mx-4 mt-3 bg-red-50 border border-red-200 text-red-600 px-4 py-2 rounded-lg text-sm">
                  {error}
                </div>
              )}

              <div className="flex-1 p-4 overflow-y-auto">
                <div className="space-y-4">
                  {isLoadingMessages ? (
                    <div className="text-center py-8 text-gray-500">Loading messages...</div>
                  ) : conversationMessages.length === 0 ? (
                    <div className="text-center py-8">
                      <p className="text-gray-500">No messages yet. Start the conversation!</p>
                    </div>
                  ) : (
                    conversationMessages.map((msg) => (
                      <div
                        key={msg.id}
                        className={`flex ${msg.senderUsername === currentUser.username ? 'justify-end' : ''}`}
                      >
                        {msg.senderUsername !== currentUser.username && (
                          <img
                            src={selectedUser.avatar}
                            alt={selectedUser.displayName}
                            className="w-8 h-8 rounded-full mr-2 object-cover"
                          />
                        )}
                        {msg.senderUsername === currentUser.username && (
                          <img
                            src={currentUser.avatar}
                            alt={currentUser.displayName}
                            className="w-8 h-8 rounded-full ml-2 order-2 object-cover"
                          />
                        )}
                        <div
                          className={`px-4 py-2 rounded-2xl max-w-xs ${
                            msg.senderUsername === currentUser.username
                              ? 'bg-purple-600 text-white rounded-br-md order-1'
                              : 'bg-gray-100 rounded-bl-md'
                          }`}
                        >
                          <p>{msg.content}</p>

                          {msg.mediaData && (
                            <div className="mt-2">
                              {msg.mediaType && msg.mediaType.startsWith('image') ? (
                                <img
                                  src={
                                    msg.mediaData.startsWith('data:')
                                      ? msg.mediaData
                                      : `data:${msg.mediaType};base64,${msg.mediaData}`
                                  }
                                  alt="Message attachment"
                                  className="max-w-xs rounded"
                                />
                              ) : msg.mediaType && msg.mediaType.startsWith('video') ? (
                                <video
                                  src={
                                    msg.mediaData.startsWith('data:')
                                      ? msg.mediaData
                                      : `data:${msg.mediaType};base64,${msg.mediaData}`
                                  }
                                  className="max-w-xs rounded"
                                  controls
                                />
                              ) : null}
                            </div>
                          )}

                          <span
                            className={`text-xs ${
                              msg.senderUsername === currentUser.username ? 'opacity-75' : 'text-gray-500'
                            }`}
                          >
                            {formatTime(msg.timestamp)}
                          </span>
                        </div>
                      </div>
                    ))
                  )}
                </div>
              </div>

              <div className="p-4 border-t border-gray-200">
                <form onSubmit={handleSendMessage} className="flex items-center space-x-2">
                  <button
                    type="button"
                    disabled
                    title="Emoji picker coming soon"
                    className="p-2 rounded-full opacity-40 cursor-not-allowed"
                  >
                    <Smile className="w-5 h-5 text-gray-600" />
                  </button>

                  <input
                    type="text"
                    value={message}
                    onChange={(e) => setMessage(e.target.value)}
                    placeholder="Type a message..."
                    maxLength={1000}
                    className="flex-1 px-4 py-2 border border-gray-300 rounded-full focus:ring-2 focus:ring-purple-500 focus:border-transparent"
                  />

                  <button
                    type="submit"
                    aria-label="Send message"
                    disabled={!message.trim() || isLoading}
                    className="bg-purple-600 text-white p-2 rounded-full hover:bg-purple-700 transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
                  >
                    {isLoading ? (
                      <div className="w-5 h-5 border-2 border-white border-t-transparent rounded-full animate-spin"></div>
                    ) : (
                      <Send className="w-5 h-5" />
                    )}
                  </button>
                </form>
              </div>
            </>
          ) : (
            <div className="flex-1 flex items-center justify-center">
              <div className="text-center">
                <div className="w-16 h-16 bg-gray-100 rounded-full flex items-center justify-center mx-auto mb-4">
                  <Send className="w-8 h-8 text-gray-400" />
                </div>
                <h3 className="text-lg font-semibold text-gray-900 mb-2">Select a conversation</h3>
                <p className="text-gray-500">Choose a user from the list to start messaging</p>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default MessagesPage;

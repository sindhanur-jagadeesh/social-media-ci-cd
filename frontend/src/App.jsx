import React, { useState, useEffect, useCallback } from 'react';
import LoginPage from './components/Auth/LoginPage';
import SignupPage from './components/Auth/SignupPage';
import Navbar from './components/Navigation/Navbar';
import HomePage from './components/Feed/HomePage';
import ProfilePage from './components/Profile/ProfilePage';
import MessagesPage from './components/Messages/MessagesPage';
import BookmarksPage from './components/Bookmarks/BookmarksPage';
import SettingsPage from './components/Settings/SettingsPage';
import { authAPI, usersAPI, messagesAPI } from './services/api';

const DEMO_USERS = [
  {
    id: 999901,
    username: 'rahul_dev',
    displayName: 'Rahul Kumar',
    email: 'rahul.demo@example.com',
    avatar: 'https://images.pexels.com/photos/1040880/pexels-photo-1040880.jpeg?auto=compress&cs=tinysrgb&w=150',
    bio: 'Full Stack Developer | React Enthusiast',
    location: 'Mumbai, India',
    followers: 245,
    following: [],
    isDemo: true,
  },
  {
    id: 999902,
    username: 'praveen_tech',
    displayName: 'Praveen Singh',
    email: 'praveen.demo@example.com',
    avatar: 'https://images.pexels.com/photos/1043471/pexels-photo-1043471.jpeg?auto=compress&cs=tinysrgb&w=150',
    bio: 'Software Engineer | Tech Blogger',
    location: 'Bangalore, India',
    followers: 189,
    following: [],
    isDemo: true,
  },
  {
    id: 999903,
    username: 'sarah_design',
    displayName: 'Sarah Wilson',
    email: 'sarah.demo@example.com',
    avatar: 'https://images.pexels.com/photos/1036623/pexels-photo-1036623.jpeg?auto=compress&cs=tinysrgb&w=150',
    bio: 'UI/UX Designer | Creative Mind',
    location: 'New York, USA',
    followers: 312,
    following: [],
    isDemo: true,
  },
];

const DEMO_POSTS = [
  {
    id: 999901,
    userId: 999901,
    content: 'Just finished building a responsive React component! The hooks API keeps state management clean.',
    hashtags: ['react', 'javascript', 'webdev'],
    timestamp: '2 hours ago',
    likes: 24,
    comments: 5,
    likedBy: [],
    mediaUrls: [],
  },
  {
    id: 999902,
    userId: 999902,
    content: 'Containerized our Spring Boot API with multi-stage Docker builds and non-root runtime users.',
    hashtags: ['docker', 'springboot', 'devops'],
    timestamp: '4 hours ago',
    likes: 18,
    comments: 3,
    likedBy: [],
    mediaUrls: [],
  },
  {
    id: 999903,
    userId: 999903,
    content: 'New design system is ready! Clean, modern, and accessible. What do you think?',
    hashtags: ['design', 'ui', 'ux'],
    timestamp: '6 hours ago',
    likes: 42,
    comments: 8,
    likedBy: [],
    mediaUrls: [],
  },
];

function App() {
  const [currentUser, setCurrentUser] = useState(null);
  const [isInitializing, setIsInitializing] = useState(true);
  const [appError, setAppError] = useState('');
  const [currentPage, setCurrentPage] = useState('home');
  const [authMode, setAuthMode] = useState('login');
  const [bookmarkedPosts, setBookmarkedPosts] = useState([]);
  const [users, setUsers] = useState([]);
  const [posts, setPosts] = useState([]);
  const [notifications, setNotifications] = useState([]);
  const [conversations, setConversations] = useState({});
  const [likedPosts, setLikedPosts] = useState(new Set());

  const loadConversations = useCallback(async () => {
    try {
      const conversationsData = await messagesAPI.getAllConversations();
      const convMap = {};
      (conversationsData?.conversations || []).forEach((conv) => {
        if (conv?.partner?.username) {
          convMap[conv.partner.username] = {
            partner: conv.partner,
            lastMessage: conv.lastMessage || null,
            unreadCount: conv.unreadCount || 0,
          };
        }
      });
      setConversations(convMap);
    } catch (error) {
      setAppError(error.message || 'Failed to load conversations.');
    }
  }, []);

  const loadUsers = useCallback(async () => {
    try {
      const usersData = await usersAPI.getAllUsers();
      setUsers(Array.isArray(usersData) ? usersData : []);
    } catch (error) {
      setAppError(error.message || 'Failed to load users.');
    }
  }, []);

  useEffect(() => {
    const initAuth = async () => {
      const token = localStorage.getItem('authToken');
      if (!token) {
        setIsInitializing(false);
        return;
      }
      try {
        const userData = await authAPI.getCurrentUser();
        setCurrentUser(userData);
      } catch {
        localStorage.removeItem('authToken');
      } finally {
        setIsInitializing(false);
      }
    };
    initAuth();
  }, []);

  useEffect(() => {
    if (currentUser) {
      setAppError('');
      loadUsers();
      loadConversations();
      setPosts(DEMO_POSTS);
      setNotifications([
        {
          id: 1,
          type: 'like',
          fromUserId: 999901,
          message: 'Demo: liked a post',
          timestamp: '2 minutes ago',
          read: false,
          postId: 999901,
        },
        {
          id: 2,
          type: 'follow',
          fromUserId: 999902,
          message: 'Demo: started following you',
          timestamp: '1 hour ago',
          read: false,
        },
      ]);
    }
  }, [currentUser, loadUsers, loadConversations]);

  const handleLogin = (userData) => {
    setCurrentUser(userData.user);
    setAppError('');
  };

  const handleSignup = (userData) => {
    setCurrentUser(userData.user);
    setAppError('');
  };

  const handleLogout = () => {
    authAPI.logout();
    setCurrentUser(null);
    setCurrentPage('home');
    setUsers([]);
    setPosts([]);
    setNotifications([]);
    setConversations({});
    setBookmarkedPosts([]);
    setLikedPosts(new Set());
    setAppError('');
  };

  const handleCreatePost = (newPost) => {
    // Posts are client-side demo state (no backend posts API in this stack)
    const localPost = {
      ...newPost,
      id: Date.now(),
      userId: currentUser.id,
      timestamp: 'now',
      likes: 0,
      comments: 0,
      likedBy: [],
      mediaUrls: newPost.media ? newPost.media.map((m) => (typeof m === 'string' ? m : m.url)) : [],
    };
    setPosts((prev) => [localPost, ...prev]);
  };

  const handleLikePost = (postId) => {
    const isLiked = likedPosts.has(postId);

    setLikedPosts((prev) => {
      const next = new Set(prev);
      if (isLiked) next.delete(postId);
      else next.add(postId);
      return next;
    });

    setPosts((prev) =>
      prev.map((post) => {
        if (post.id === postId) {
          return {
            ...post,
            likes: isLiked ? Math.max(0, (post.likes || 0) - 1) : (post.likes || 0) + 1,
            likedBy: isLiked
              ? (post.likedBy || []).filter((id) => id !== currentUser.id)
              : [...(post.likedBy || []), currentUser.id],
          };
        }
        return post;
      })
    );
  };

  const handleBookmarkPost = (postId) => {
    setBookmarkedPosts((prev) =>
      prev.includes(postId) ? prev.filter((id) => id !== postId) : [...prev, postId]
    );
  };

  const handleFollowUser = async (username) => {
    try {
      setAppError('');
      const updatedTarget = await usersAPI.followUser(username);
      setUsers((prev) =>
        prev.map((u) => (u.username === username ? updatedTarget : u))
      );
      setCurrentUser((prev) => ({
        ...prev,
        following: Array.from(new Set([...(prev.following || []), updatedTarget.id])),
      }));
    } catch (error) {
      setAppError(error.message || 'Failed to follow user.');
    }
  };

  const handleUnfollowUser = async (username) => {
    try {
      setAppError('');
      const updatedTarget = await usersAPI.unfollowUser(username);
      setUsers((prev) =>
        prev.map((u) => (u.username === username ? updatedTarget : u))
      );
      setCurrentUser((prev) => ({
        ...prev,
        following: (prev.following || []).filter((id) => id !== updatedTarget.id),
      }));
    } catch (error) {
      setAppError(error.message || 'Failed to unfollow user.');
    }
  };

  const handleUpdateProfile = async (updatedData) => {
    setAppError('');
    try {
      const backendUser = await usersAPI.updateUser(updatedData);
      setCurrentUser(backendUser);
      setUsers((prev) =>
        prev.map((u) => (u.id === backendUser.id ? { ...u, ...backendUser } : u))
      );
    } catch (error) {
      setAppError(error.message || 'Failed to update profile.');
      throw error;
    }
  };

  const markNotificationAsRead = (notificationId) => {
    setNotifications((prev) =>
      prev.map((n) => (n.id === notificationId ? { ...n, read: true } : n))
    );
  };

  const markAllNotificationsAsRead = () => {
    setNotifications((prev) => prev.map((n) => ({ ...n, read: true })));
  };

  const feedUsers = [...users, ...DEMO_USERS.filter((d) => !users.some((u) => u.id === d.id))];

  if (isInitializing) {
    return (
      <div className="min-h-screen bg-gray-50 flex items-center justify-center">
        <div className="text-center">
          <div className="w-10 h-10 border-4 border-purple-600 border-t-transparent rounded-full animate-spin mx-auto mb-3"></div>
          <p className="text-gray-600 text-sm">Loading session...</p>
        </div>
      </div>
    );
  }

  if (!currentUser) {
    return authMode === 'login' ? (
      <LoginPage onLogin={handleLogin} switchToSignup={() => setAuthMode('signup')} />
    ) : (
      <SignupPage onSignup={handleSignup} switchToLogin={() => setAuthMode('login')} />
    );
  }

  const renderPage = () => {
    switch (currentPage) {
      case 'home':
        return (
          <HomePage
            currentUser={currentUser}
            users={feedUsers}
            posts={posts}
            onCreatePost={handleCreatePost}
            onLikePost={handleLikePost}
            onBookmarkPost={handleBookmarkPost}
            bookmarkedPosts={bookmarkedPosts}
            onFollowUser={handleFollowUser}
            onUnfollowUser={handleUnfollowUser}
          />
        );
      case 'profile':
        return (
          <ProfilePage
            currentUser={currentUser}
            users={users}
            posts={posts}
            onUpdateProfile={handleUpdateProfile}
            setCurrentPage={setCurrentPage}
          />
        );
      case 'messages':
        return (
          <MessagesPage
            currentUser={currentUser}
            users={users}
            conversations={conversations}
            onConversationsChange={loadConversations}
          />
        );
      case 'bookmarks': {
        const bookmarkedPostsData = posts.filter((post) => bookmarkedPosts.includes(post.id));
        return (
          <BookmarksPage
            currentUser={currentUser}
            users={feedUsers}
            posts={bookmarkedPostsData}
            onLikePost={handleLikePost}
            onBookmarkPost={handleBookmarkPost}
            bookmarkedPosts={bookmarkedPosts}
          />
        );
      }
      case 'settings':
        return (
          <SettingsPage
            currentUser={currentUser}
            onUpdateProfile={handleUpdateProfile}
            onLogout={handleLogout}
          />
        );
      default:
        return (
          <HomePage
            currentUser={currentUser}
            users={feedUsers}
            posts={posts}
            onCreatePost={handleCreatePost}
            onLikePost={handleLikePost}
            onBookmarkPost={handleBookmarkPost}
            bookmarkedPosts={bookmarkedPosts}
            onFollowUser={handleFollowUser}
            onUnfollowUser={handleUnfollowUser}
          />
        );
    }
  };

  return (
    <div className="min-h-screen bg-gray-50">
      <Navbar
        currentUser={currentUser}
        currentPage={currentPage}
        setCurrentPage={setCurrentPage}
        notifications={notifications}
        markNotificationAsRead={markNotificationAsRead}
        markAllNotificationsAsRead={markAllNotificationsAsRead}
        users={feedUsers}
        posts={posts}
        onLogout={handleLogout}
      />

      <div className="pl-24 p-6">
        {appError && (
          <div
            role="alert"
            className="max-w-4xl mx-auto mb-4 bg-red-50 border border-red-200 text-red-700 px-4 py-3 rounded-lg text-sm flex items-center justify-between"
          >
            <span>{appError}</span>
            <button
              type="button"
              onClick={() => setAppError('')}
              className="text-red-500 hover:text-red-700 font-semibold ml-4"
            >
              Dismiss
            </button>
          </div>
        )}
        {renderPage()}
      </div>
    </div>
  );
}

export default App;

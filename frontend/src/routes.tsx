import type { RouteObject } from 'react-router';
import ActivityFormPage from './components/ActivityFormPage';
import AdminDashboardPage from './components/AdminDashboardPage';
import AdminTripsPage from './components/AdminTripsPage';
import AdminUsersPage from './components/AdminUsersPage';
import AiGeneratorPage from './components/AiGeneratorPage';
import AiReorganizationPage from './components/AiReorganizationPage';
import AppLayout from './components/AppLayout';
import ErrorPage from './components/ErrorPage';
import HomePage from './components/HomePage';
import InvitationPage from './components/InvitationPage';
import LoginPage from './components/LoginPage';
import ProfilePage from './components/ProfilePage';
import PublicTripPage from './components/PublicTripPage';
import PublicTripsPage from './components/PublicTripsPage';
import RegisterPage from './components/RegisterPage';
import RequireAdmin from './components/RequireAdmin';
import RequireAuth from './components/RequireAuth';
import TripDetailPage from './components/TripDetailPage';
import TripFormPage from './components/TripFormPage';
import TripList from './components/TripList';

/** One route per screen in docs/analysis.md; the home page, trips, profile, auth, public itineraries, user management, trip moderation and the administrator dashboard are built so far. */
export const routes: RouteObject[] = [
  {
    element: <AppLayout />,
    children: [
      {
        errorElement: <ErrorPage />,
        children: [
          { path: '/', element: <HomePage /> },
          { path: '/public', element: <PublicTripsPage /> },
          { path: '/public/:tripId', element: <PublicTripPage /> },
          { path: '/login', element: <LoginPage /> },
          { path: '/register', element: <RegisterPage /> },
          {
            // Every screen below needs a logged-in user.
            element: <RequireAuth />,
            children: [
              // The link of an invitation email: someone without an account is sent to log in or
              // register and comes back here (the login keeps where they were heading).
              { path: '/invitations/:token', element: <InvitationPage /> },
              { path: '/trips', element: <TripList /> },
              { path: '/trips/new', element: <TripFormPage /> },
              { path: '/trips/:tripId', element: <TripDetailPage /> },
              { path: '/trips/:tripId/edit', element: <TripFormPage /> },
              { path: '/trips/:tripId/activities/new', element: <ActivityFormPage /> },
              {
                path: '/trips/:tripId/activities/:activityId/edit',
                element: <ActivityFormPage />,
              },
              { path: '/trips/:tripId/ai-generator', element: <AiGeneratorPage /> },
              { path: '/trips/:tripId/ai-reorganization', element: <AiReorganizationPage /> },
              { path: '/profile', element: <ProfilePage /> },
              {
                // Only the administrator; anyone else gets the 403 error page.
                element: <RequireAdmin />,
                children: [
                  { path: '/admin', element: <AdminDashboardPage /> },
                  { path: '/admin/users', element: <AdminUsersPage /> },
                  { path: '/admin/trips', element: <AdminTripsPage /> },
                ],
              },
            ],
          },
          { path: '*', element: <ErrorPage notFound /> },
        ],
      },
    ],
  },
];

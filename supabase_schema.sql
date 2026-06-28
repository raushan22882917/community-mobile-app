-- SQL Schema to create the tables required for Community Hero in Supabase.
-- Copy and execute this script directly in your Supabase SQL Editor.

-- Enable UUID extension if not already enabled
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

----------------------------------------------------
-- 1. Create the 'profiles' table with roles support
-- Supported roles are: 'civilian', 'admin', 'municipal', 'worker'
----------------------------------------------------
CREATE TABLE IF NOT EXISTS public.profiles (
    id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE, -- Maps to Supabase Auth User ID
    username TEXT NOT NULL,
    email TEXT NOT NULL UNIQUE,
    role TEXT NOT NULL DEFAULT 'civilian' CHECK (role IN ('civilian', 'admin', 'municipal', 'worker')),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL
);

----------------------------------------------------
-- 2. Trigger to automatically create a profile in public.profiles
-- when a new user signs up in auth.users
----------------------------------------------------
CREATE OR REPLACE FUNCTION public.handle_new_user()
RETURNS TRIGGER AS $$
BEGIN
  INSERT INTO public.profiles (id, username, email, role)
  VALUES (
    NEW.id,
    COALESCE(NEW.raw_user_meta_data->>'username', split_part(NEW.email, '@', 1)),
    NEW.email,
    COALESCE(NEW.raw_user_meta_data->>'role', 'civilian')
  )
  ON CONFLICT (id) DO NOTHING;
  RETURN NEW;
END;
$$ LANGUAGE plpgsql SECURITY DEFINER;

-- Create the trigger
DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
CREATE TRIGGER on_auth_user_created
  AFTER INSERT ON auth.users
  FOR EACH ROW EXECUTE FUNCTION public.handle_new_user();

----------------------------------------------------
-- 3. Create 'reports' table (as requested by user)
----------------------------------------------------
CREATE TABLE IF NOT EXISTS public.reports (
    id SERIAL PRIMARY KEY,
    user_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE,
    description TEXT NOT NULL,
    location TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'in_progress', 'resolved')),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL
);

----------------------------------------------------
-- 4. Create 'comments' table for reports (as requested by user)
----------------------------------------------------
CREATE TABLE IF NOT EXISTS public.report_comments (
    id SERIAL PRIMARY KEY,
    report_id INTEGER REFERENCES public.reports(id) ON DELETE CASCADE,
    user_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE,
    content TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL
);

----------------------------------------------------
-- 5. Create the 'issues' table (Required for the Android App)
----------------------------------------------------
CREATE TABLE IF NOT EXISTS public.issues (
    id SERIAL PRIMARY KEY,
    title TEXT NOT NULL,
    description TEXT NOT NULL,
    category TEXT NOT NULL,
    severity TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'Reported',
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    address TEXT NOT NULL,
    "photoPath" TEXT NOT NULL DEFAULT '',
    timestamp BIGINT NOT NULL,
    "reportedBy" TEXT NOT NULL,
    upvotes INTEGER NOT NULL DEFAULT 0,
    validations INTEGER NOT NULL DEFAULT 0,
    "aiRecommendation" TEXT NOT NULL DEFAULT ''
);

----------------------------------------------------
-- 6. Create the 'comments' table for issues (Required for the Android App)
----------------------------------------------------
CREATE TABLE IF NOT EXISTS public.comments (
    id SERIAL PRIMARY KEY,
    "issueId" INTEGER NOT NULL REFERENCES public.issues(id) ON DELETE CASCADE,
    author TEXT NOT NULL,
    text TEXT NOT NULL,
    timestamp BIGINT NOT NULL
);

----------------------------------------------------
-- 7. Create the 'user_reputations' table (Leaderboard) (Required for the Android App)
----------------------------------------------------
CREATE TABLE IF NOT EXISTS public.user_reputations (
    username TEXT PRIMARY KEY,
    points INTEGER NOT NULL DEFAULT 0,
    badge TEXT NOT NULL DEFAULT 'Bronze'
);

----------------------------------------------------
-- 8. Create the 'notifications' table (Required for the Android App)
----------------------------------------------------
CREATE TABLE IF NOT EXISTS public.notifications (
    id SERIAL PRIMARY KEY,
    type TEXT NOT NULL, -- e.g. "Issue Resolved", "AI Predictive Alert", "Reputation Update"
    title TEXT NOT NULL,
    message TEXT NOT NULL,
    timestamp BIGINT NOT NULL,
    unread BOOLEAN NOT NULL DEFAULT true,
    "colorType" TEXT NOT NULL DEFAULT 'primary'
);

----------------------------------------------------
-- 9. Enable Row Level Security (RLS) on all tables
----------------------------------------------------
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.reports ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.report_comments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.issues ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.comments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_reputations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.notifications ENABLE ROW LEVEL SECURITY;

----------------------------------------------------
-- 10. Create Row Level Security (RLS) Policies
----------------------------------------------------

-- Policies for 'profiles'
CREATE POLICY "Allow public read access to profiles" ON public.profiles FOR SELECT USING (true);
CREATE POLICY "Allow public insert access to profiles" ON public.profiles FOR INSERT WITH CHECK (true);
CREATE POLICY "Allow public update access to profiles" ON public.profiles FOR UPDATE USING (true);

-- Policies for 'reports'
CREATE POLICY "Allow public read access to reports" ON public.reports FOR SELECT USING (true);
CREATE POLICY "Allow public insert access to reports" ON public.reports FOR INSERT WITH CHECK (true);
CREATE POLICY "Allow public update access to reports" ON public.reports FOR UPDATE USING (true);
CREATE POLICY "Allow public delete access to reports" ON public.reports FOR DELETE USING (true);

-- Policies for 'report_comments'
CREATE POLICY "Allow public read access to report_comments" ON public.report_comments FOR SELECT USING (true);
CREATE POLICY "Allow public insert access to report_comments" ON public.report_comments FOR INSERT WITH CHECK (true);

-- Policies for 'issues'
CREATE POLICY "Allow public read access to issues" ON public.issues FOR SELECT USING (true);
CREATE POLICY "Allow public insert access to issues" ON public.issues FOR INSERT WITH CHECK (true);
CREATE POLICY "Allow public update access to issues" ON public.issues FOR UPDATE USING (true);
CREATE POLICY "Allow public delete access to issues" ON public.issues FOR DELETE USING (true);

-- Policies for 'comments'
CREATE POLICY "Allow public read access to comments" ON public.comments FOR SELECT USING (true);
CREATE POLICY "Allow public insert access to comments" ON public.comments FOR INSERT WITH CHECK (true);

-- Policies for 'user_reputations'
CREATE POLICY "Allow public read access to user_reputations" ON public.user_reputations FOR SELECT USING (true);
CREATE POLICY "Allow public insert/upsert access to user_reputations" ON public.user_reputations FOR INSERT WITH CHECK (true);
CREATE POLICY "Allow public update access to user_reputations" ON public.user_reputations FOR UPDATE USING (true);

-- Policies for 'notifications'
CREATE POLICY "Allow public read access to notifications" ON public.notifications FOR SELECT USING (true);
CREATE POLICY "Allow public insert access to notifications" ON public.notifications FOR INSERT WITH CHECK (true);
CREATE POLICY "Allow public update access to notifications" ON public.notifications FOR UPDATE USING (true);

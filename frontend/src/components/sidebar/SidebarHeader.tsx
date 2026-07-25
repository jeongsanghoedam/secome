'use client';

import { ChevronDown, Check } from 'lucide-react';
import { useParams } from 'next/navigation';
import { useEffect, useState, useRef } from 'react';
import Link from 'next/link';

interface Project {
  projectId: number;
  projectName: string;
  role: string;
}

export default function SidebarHeader() {
  const { projectId } = useParams<{ projectId: string }>();
  const [projects, setProjects] = useState<Project[]>([]);
  const [isOpen, setIsOpen] = useState(false);
  const dropdownRef = useRef<HTMLDivElement>(null);
  
  useEffect(() => {
    // Fetch project list
    const token = document.cookie.split('accessToken=')[1]?.split(';')[0];
    fetch('/api/projects/me', {
      headers: token ? { Authorization: `Bearer ${token}` } : {}
    })
      .then(res => res.json())
      .then(data => {
        if (Array.isArray(data)) {
          setProjects(data);
        }
      })
      .catch(console.error);
  }, []);

  useEffect(() => {
    function handleClickOutside(event: MouseEvent) {
      if (dropdownRef.current && !dropdownRef.current.contains(event.target as Node)) {
        setIsOpen(false);
      }
    }
    document.addEventListener("mousedown", handleClickOutside);
    return () => document.removeEventListener("mousedown", handleClickOutside);
  }, []);

  const currentProject = projects.find(p => p.projectId === Number(projectId));

  return (
    <div className="flex h-16 items-center px-2 border-b border-border relative" ref={dropdownRef}>
      <button 
        onClick={() => setIsOpen(!isOpen)}
        className="flex w-full items-center justify-between rounded-md px-2 py-1 hover:bg-bg-hover transition-colors"
      >
        <div className="flex items-center gap-3">
          <div className="flex h-8 w-8 items-center justify-center shrink-0 rounded-md bg-[#F4E1A1]">
            <span className="text-xl leading-none">🦊</span>
          </div>
          <span className="text-[15px] font-bold text-text-primary text-left truncate w-32">
            {currentProject ? currentProject.projectName : 'SeCoMe'}
          </span>
        </div>
        <ChevronDown size={16} className={`text-text-secondary shrink-0 transition-transform ${isOpen ? 'rotate-180' : ''}`} />
      </button>

      {isOpen && projects.length > 0 && (
        <div className="absolute top-14 left-2 right-2 bg-bg-primary shadow-card border border-border rounded-md py-1 z-50">
          {projects.map(p => (
            <Link 
              key={p.projectId} 
              href={`/projects/${p.projectId}/dashboard`}
              onClick={() => setIsOpen(false)}
              className="flex items-center justify-between px-3 py-2 text-sm text-text-primary hover:bg-bg-hover transition-colors"
            >
              <span className="truncate">{p.projectName}</span>
              {p.projectId === Number(projectId) && <Check size={14} className="text-accent" />}
            </Link>
          ))}
        </div>
      )}
    </div>
  );
}

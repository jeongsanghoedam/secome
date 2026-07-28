import { create } from 'zustand';
import { persist } from 'zustand/middleware';

interface MeetingSettingsState {
  isMicOn: boolean;
  isCamOn: boolean;
  setMicOn: (isOn: boolean) => void;
  setCamOn: (isOn: boolean) => void;
}

export const useMeetingSettingsStore = create<MeetingSettingsState>()(
  persist(
    (set) => ({
      isMicOn: true,
      isCamOn: false,
      setMicOn: (isOn) => set({ isMicOn: isOn }),
      setCamOn: (isOn) => set({ isCamOn: isOn }),
    }),
    {
      name: 'meeting-settings', // 로컬 스토리지에 저장될 키 이름
    }
  )
);

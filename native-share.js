import { App } from '@capacitor/app';
import { Share } from '@capacitor/share';
import { Filesystem, Directory } from '@capacitor/filesystem';
import { FilePicker } from '@capawesome/capacitor-file-picker';

window.CNCNativeShare = {
  Share,
  Filesystem,
  Directory,
  FilePicker,
  App
};

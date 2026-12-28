import { App } from '@capacitor/app';
import { Share } from '@capacitor/share';
import { Filesystem, Directory } from '@capacitor/filesystem';
import { FilePicker } from '@capawesome/capacitor-file-picker';
import { Capacitor, registerPlugin } from '@capacitor/core';

const PdfSaver = registerPlugin('PdfSaver');

window.CNCNativeShare = {
  Share,
  Filesystem,
  Directory,
  FilePicker,
  App,
  Capacitor,
  PdfSaver
};

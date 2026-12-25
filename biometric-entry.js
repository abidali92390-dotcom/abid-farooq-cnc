import { BiometricAuth } from '@aparajita/capacitor-biometric-auth';

window.CncBiometric = {
  check: async () => {
    const result = await BiometricAuth.checkBiometry();
    return result.isAvailable;
  },

  authenticate: async () => {
    return await BiometricAuth.authenticate({
      reason: 'ایپ کھولنے کے لیے فنگرپرنٹ کی تصدیق کریں',
      androidTitle: 'Abid Farooq CNC',
      androidSubtitle: 'فنگرپرنٹ سے تصدیق کریں',
      allowDeviceCredential: false
    });
  }
};

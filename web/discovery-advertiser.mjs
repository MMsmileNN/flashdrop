import { spawn } from 'node:child_process';

export const FLASHDROP_SERVICE_TYPE = '_flashdrop._tcp.';

export function createDeviceInfo({ port, lanIp, hostName = 'Web Browser' }) {
  const host = lanIp || 'localhost';
  return {
    id: `web-${host.replaceAll('.', '-')}-${port}`,
    name: hostName,
    platform: 'WEB',
    serviceName: `FlashDrop-${hostName}`,
    serviceType: FLASHDROP_SERVICE_TYPE,
    host,
    port,
    wsUrl: `ws://${host}:${port}/ws`,
    capabilities: ['lan', 'websocket', 'web'],
    signalLabel: 'WEB',
  };
}

export function startDiscoveryAdvertisement(deviceInfo) {
  if (process.env.FD_DISABLE_DISCOVERY === '1') return null;
  if (process.platform !== 'darwin') return null;

  const child = spawn('dns-sd', [
    '-R',
    deviceInfo.serviceName,
    '_flashdrop._tcp',
    'local',
    String(deviceInfo.port),
    `deviceId=${deviceInfo.id}`,
    `platform=${deviceInfo.platform}`,
    `ws=${deviceInfo.wsUrl}`,
    `capabilities=${deviceInfo.capabilities.join(',')}`,
  ], {
    stdio: ['ignore', 'ignore', 'pipe'],
  });

  child.stderr.on('data', (data) => {
    console.warn(`[NSD] ${data.toString().trim()}`);
  });

  child.on('error', (error) => {
    console.warn(`[NSD] Discovery advertisement unavailable: ${error.message}`);
  });

  return child;
}

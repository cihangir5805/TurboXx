/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import { useMemo, useState } from 'react';
import {
  AlertTriangle,
  CheckCircle2,
  Cpu,
  Download,
  FileCode2,
  GitBranch,
  Layers,
  ShieldCheck,
  Smartphone,
} from 'lucide-react';
import repoData from './generated-repo-data.json';

interface ChangedFile {
  status: string;
  path: string;
  lines: number;
  content: string;
}

const files = (repoData.changedFiles ?? []) as ChangedFile[];

export default function App() {
  const [selectedPath, setSelectedPath] = useState<string>(
    files.find((f) => f.path.endsWith('MainActivity.kt'))?.path ?? files[0]?.path ?? '',
  );
  const [query, setQuery] = useState('');

  const filteredFiles = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return files;
    return files.filter((f) => f.path.toLowerCase().includes(q));
  }, [query]);

  const activeFile = useMemo(
    () => files.find((f) => f.path === selectedPath) ?? filteredFiles[0] ?? null,
    [selectedPath, filteredFiles],
  );

  return (
    <div className="min-h-screen bg-[#050608] text-slate-100 antialiased">
      <div className="mx-auto max-w-7xl px-4 py-8 sm:px-6">
        {/* Header */}
        <header className="mb-8 rounded-2xl border border-purple-500/35 bg-[#0B0D14] p-6 shadow-lg shadow-purple-950/20">
          <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
            <div>
              <div className="mb-2 flex flex-wrap items-center gap-2 text-xs font-bold tracking-widest text-purple-300 uppercase">
                <Cpu className="h-4 w-4 text-rose-400" />
                <span>TurboX Android · v0.6.1</span>
                <span className="rounded border border-cyan-400/30 bg-cyan-500/10 px-2 py-0.5 text-cyan-300">
                  Omix O1 Icon · Android 15 (API 35)
                </span>
              </div>
              <h1 className="text-2xl font-bold tracking-tight text-white sm:text-3xl">
                Kotlin &amp; Jetpack Compose Kaynak Kodu ({repoData.branch})
              </h1>
              <p className="mt-1 text-sm text-slate-400">
                Kaynak depo:{' '}
                <a
                  href={repoData.repoUrl}
                  target="_blank"
                  rel="noreferrer"
                  className="text-purple-300 underline decoration-purple-500/40 underline-offset-4 hover:text-purple-200"
                >
                  {repoData.repoUrl}
                </a>{' '}
                · Dal: <code className="text-rose-300">{repoData.branch}</code> (Commit:{' '}
                <code className="text-slate-200">{repoData.commitHash}</code>)
              </p>
            </div>

            <div className="flex flex-wrap gap-2.5">
              <a
                href="/turbox-gemini-turbox-source.zip"
                download
                className="inline-flex items-center gap-2 rounded-xl bg-gradient-to-r from-purple-600 to-rose-500 px-4 py-2.5 text-xs font-bold text-white transition hover:opacity-90"
              >
                <Download className="h-4 w-4" />
                Tam Proje ZIP
              </a>
              <a
                href="/turbox-gemini-turbox.patch"
                download
                className="inline-flex items-center gap-2 rounded-xl border border-purple-400/40 bg-purple-500/15 px-4 py-2.5 text-xs font-bold text-purple-200 transition hover:bg-purple-500/25"
              >
                <GitBranch className="h-4 w-4" />
                Git Patch (.patch)
              </a>
              <a
                href="/turbox-gemini-turbox.bundle"
                download
                className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-[#11141F] px-4 py-2.5 text-xs font-bold text-slate-200 transition hover:border-purple-400/40"
              >
                <Layers className="h-4 w-4" />
                Git Bundle
              </a>
            </div>
          </div>
        </header>

        {/* Honest Environment & Safety Notes */}
        <div className="mb-8 grid gap-4 md:grid-cols-2">
          <div className="rounded-2xl border border-rose-500/30 bg-rose-500/5 p-5">
            <div className="mb-2 flex items-center gap-2 text-sm font-bold text-rose-300">
              <AlertTriangle className="h-4 w-4" />
              <span>Yerel Derleme / APK Durumu</span>
            </div>
            <p className="text-xs leading-relaxed text-slate-300">
              Bu çalışma ortamı Node.js tabanlıdır; içinde JDK ve Android SDK bulunmadığından{' '}
              <code>assembleDebug</code> veya Gradle birim testleri bu sunucuda çalıştırılamadı.
              Yukarıdaki <strong>Tam Proje ZIP</strong> veya <strong>Git Bundle</strong> ile
              Android Studio ya da GitHub Actions (<code>.github/workflows/android.yml</code>)
              üzerinden APK oluşturabilirsiniz.
            </p>
          </div>

          <div className="rounded-2xl border border-purple-400/30 bg-purple-500/5 p-5">
            <div className="mb-2 flex items-center gap-2 text-sm font-bold text-purple-300">
              <ShieldCheck className="h-4 w-4" />
              <span>Güvenlik ve Gerçekçilik İlkeleri</span>
            </div>
            <p className="text-xs leading-relaxed text-slate-300">
              Isınma koruması kapatılmaz, işlemciye rastgele frekans yazılmaz, anti-cheat aşılmaya
              çalışılmaz ve desteklenmeyen cihazlarda sahte CPU, GPU veya FPS değeri gösterilmez.
            </p>
          </div>
        </div>

        {/* Highlights */}
        <div className="mb-8 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          {[
            {
              icon: Smartphone,
              title: 'Neon Mor & Kırmızı Arayüz',
              desc: 'Derin siyah/antrasit zemin, özel vektör TurboX logosu, 5 sekmeli navigasyon ve küçük ekran uyumu.',
            },
            {
              icon: Layers,
              title: 'Gaming Mode & Oyunlar',
              desc: 'Ana ekranda Gaming Mode kontrolü, tüm yüklü oyunlar için profil, RAM temizliği ve Game Mode CLI.',
            },
            {
              icon: Cpu,
              title: 'Canlı İzleme & Yüzen HUD',
              desc: 'Ayrı Monitoring sekmesi, çekirdek bazlı CPU, GPU, termal, Hz ve Shizuku/Root ile gerçek FPS.',
            },
            {
              icon: CheckCircle2,
              title: 'Ayarlar & Yetki Merkezi',
              desc: 'Yenileme sıklığı tercihi, izin durum göstergeleri, Shizuku PC’siz rehber ve donanım matrisi.',
            },
          ].map((item) => {
            const Icon = item.icon;
            return (
              <div
                key={item.title}
                className="rounded-xl border border-white/10 bg-[#0B0D14] p-4"
              >
                <Icon className="mb-2 h-5 w-5 text-purple-300" />
                <h2 className="text-sm font-bold text-white">{item.title}</h2>
                <p className="mt-1 text-xs leading-relaxed text-slate-400">{item.desc}</p>
              </div>
            );
          })}
        </div>

        {/* Code Explorer */}
        <div className="grid gap-4 lg:grid-cols-12">
          <aside className="rounded-2xl border border-white/10 bg-[#0E1628] p-4 lg:col-span-4">
            <div className="mb-3 flex items-center justify-between">
              <h2 className="text-xs font-bold tracking-wider text-cyan-300 uppercase">
                Değiştirilen Dosyalar ({files.length})
              </h2>
            </div>
            <input
              type="text"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Dosya ara..."
              className="mb-3 w-full rounded-lg border border-white/10 bg-[#060912] px-3 py-2 text-xs text-white placeholder-slate-500 focus:border-cyan-400 focus:outline-none"
            />
            <div className="max-h-[540px] space-y-1 overflow-y-auto pr-1">
              {filteredFiles.map((file) => {
                const selected = activeFile?.path === file.path;
                return (
                  <button
                    key={file.path}
                    type="button"
                    onClick={() => setSelectedPath(file.path)}
                    className={`flex w-full items-center justify-between rounded-lg px-3 py-2 text-left text-xs transition ${
                      selected
                        ? 'border border-cyan-400/40 bg-cyan-400/15 text-cyan-200'
                        : 'border border-transparent text-slate-300 hover:bg-white/5'
                    }`}
                  >
                    <span className="flex min-w-0 items-center gap-2">
                      <FileCode2 className="h-3.5 w-3.5 shrink-0 text-violet-300" />
                      <span className="truncate font-mono">{file.path}</span>
                    </span>
                    <span className="ml-2 shrink-0 rounded bg-white/5 px-1.5 py-0.5 text-[10px] text-slate-400">
                      {file.status} · {file.lines}L
                    </span>
                  </button>
                );
              })}
            </div>
          </aside>

          <main className="rounded-2xl border border-white/10 bg-[#0E1628] p-4 lg:col-span-8">
            {activeFile ? (
              <>
                <div className="mb-3 flex items-center justify-between border-b border-white/10 pb-3">
                  <code className="text-xs font-semibold text-cyan-300">{activeFile.path}</code>
                  <span className="text-xs text-slate-400">{activeFile.lines} satır</span>
                </div>
                <pre className="max-h-[560px] overflow-auto rounded-xl bg-[#060912] p-4 font-mono text-xs leading-relaxed text-slate-200">
                  {activeFile.content}
                </pre>
              </>
            ) : (
              <p className="text-sm text-slate-400">Dosya bulunamadı.</p>
            )}
          </main>
        </div>
      </div>
    </div>
  );
}

import { readdirSync, existsSync, mkdirSync, mkdtempSync } from 'node:fs'
import { resolve, join, delimiter } from 'node:path'
import { execFileSync } from 'node:child_process'
import { fileURLToPath } from 'node:url'
process.chdir(fileURLToPath(new URL('.',import.meta.url)))
const paper=resolve(process.argv[2] || '../.work/paper-ensayo')
const libs=join(paper,'libraries')
if (!existsSync(libs)) throw Error('Indicá la carpeta de Paper. Ver README.')
const cp=readdirSync(libs,{recursive:true}).filter(n=>/^(paper-api-|guava-|gson-|adventure-|bungeecord-chat-|annotations-|examination-|sqlite-jdbc-|snakeyaml-2[.]2|slf4j-api-).*\.jar$/.test(n.split(/[\\/]/).pop())).map(n=>join(libs,n))
const extensions=readdirSync(join(paper,'plugins')).filter(n=>/^(AuthMe-|floodgate-spigot[-.]|PlaceholderAPI-).*jar$/i.test(n))
const run=(app,...args)=>execFileSync(app,args,{stdio:'inherit',windowsHide:true})
const flags=['-encoding','UTF-8','--release','25','-proc:none']
mkdirSync('build',{recursive:true})
const staging=mkdtempSync('build/classes-')
const output=[]
for (const name of ['PelaRedes','PelaEmotes','PelaJobs','PelaRanks','PelaStore']) {
  if(name==='PelaStore' && process.argv.includes('--sin-tienda')) continue
  const dest=join(staging,name)
  const jars=name==='PelaStore'?[...cp,...extensions.map(n=>join(paper,'plugins',n))]:cp
  const files=readdirSync(name).filter(n=>n.endsWith('.java')).map(n=>join(name,n))
  run('javac',...flags,'-cp',jars.join(delimiter),'-d',dest,...files)
  const resources=readdirSync(name).filter(n=>n.endsWith('.yml')).sort().reverse().flatMap(n=>['-C',name,n])
  const artifact=join('build',name+'.jar')
  run('jar','--create','--date=2026-01-01T00:00:00Z','--file',artifact,'-C',dest,'uy',...resources)
  output.push(artifact)
  console.log('OK',artifact)
}
const testCp=[...cp,...output,staging].join(delimiter)
run('javac',...flags,'-cp',testCp,'-d',staging,'test/Checks.java')
run('java','--enable-native-access=ALL-UNNAMED','-ea','-cp',testCp,'uy.pelacraft.publico.Checks')

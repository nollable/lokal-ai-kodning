import sys,re
p=sys.argv[1]
raw=open(p,'rb').read(); bom=raw.startswith(b'\xef\xbb\xbf'); s=raw.decode('utf-8-sig'); nl='\r\n' if '\r\n' in s else '\n'; s=s.replace('\r\n','\n')
if '**Given tests:**' in s: sys.exit('already')
M='src/main/java/nu/kson/portfolio/'; T='src/test/java/nu/kson/portfolio/'
def block(tid):
    m=re.search(r'(?m)^### \[[ x]\] '+tid+r':.*$',s); 
    if not m: sys.exit('no '+tid)
    n=re.search(r'(?m)^### ',s[m.end():]); end=m.end()+n.start() if n else len(s)
    return m.start(),end
def edit(tid,fn):
    global s
    a,b=block(tid); s=s[:a]+fn(s[a:b])+s[b:]
def add_reads(tid,paths):
    def fn(blk):
        lines=''.join(f'- `{x}`\n' for x in paths)
        if '**Read:**\n' in blk:
            i=blk.index('**Read:**\n')+len('**Read:**\n')
            existing=set(re.findall(r'`([^`]+)`',blk[i:blk.find('\n\n',i)]))
            lines=''.join(f'- `{x}`\n' for x in paths if x not in existing)
            return blk[:i]+lines+blk[i:]
        i=blk.index('**Files:**\n'); j=blk.index('\n\n',i)+2
        return blk[:j]+'**Read:**\n'+lines+'\n'+blk[j:]
    edit(tid,fn)
def move_to_given(tid,path):
    def fn(blk):
        line=f'- `{path}`\n'
        if line not in blk: sys.exit(f'{tid}: {path} not in files')
        blk=blk.replace(line,'',1)
        i=blk.index('**Files:**\n'); j=blk.index('\n\n',i)
        files_part=blk[i:j]
        given=f'\n\n**Given tests:**\n{line}'
        if files_part.strip()=='**Files:**':
            blk=blk[:i]+'**Given tests:**\n'+line+blk[j+1:]
        else:
            blk=blk[:j]+given.rstrip('\n')+blk[j:]
        return blk
    edit(tid,fn)
H=M+'domain/homelab/'; PO=M+'application/homelab/port/'
add_reads('T11',[H+'SensorReading.java',H+'ClusterStatus.java',H+'HomelabSummary.java'])
add_reads('T12',[PO+'out/SensorReader.java',PO+'out/ClusterStatusReader.java',PO+'in/GetHomelabSummaryUseCase.java',H+'HomelabSummary.java',H+'HomelabStatus.java',H+'SensorReading.java',H+'ClusterStatus.java'])
add_reads('T13',[PO+'out/SensorReader.java',PO+'out/ClusterStatusReader.java',H+'HomelabSummary.java',H+'SensorReading.java',H+'ClusterStatus.java'])
add_reads('T14',[PO+'out/SensorReader.java',PO+'out/SourceUnavailableException.java',H+'SensorReading.java'])
add_reads('T15',[PO+'out/ClusterStatusReader.java',PO+'out/SourceUnavailableException.java',H+'ClusterStatus.java'])
P=M+'domain/project/'
add_reads('T17',[P+'Project.java',P+'ProjectDetails.java',P+'ProjectStatus.java',P+'Slug.java',M+'domain/DomainValidationException.java'])
add_reads('T18',[M+'application/project/port/in/ProjectQueryUseCase.java',M+'application/project/ProjectService.java',M+'adapter/in/web/ProjectResponse.java'])
add_reads('T19',[M+'application/project/port/in/ProjectAdminUseCase.java',M+'application/project/ProjectService.java',M+'adapter/in/web/ProjectRequest.java',M+'adapter/in/web/ProjectResponse.java',M+'adapter/in/web/ProjectWebMapper.java',T+'support/InMemoryProjectRepository.java'])
add_reads('T20',[PO+'in/GetHomelabSummaryUseCase.java',H+'HomelabSummary.java',H+'SensorReading.java',H+'ClusterStatus.java',H+'HomelabStatus.java'])
move_to_given('T16',T+'config/ApplicationConfigTest.java')
move_to_given('T21',T+'config/WebConfigTest.java')
move_to_given('T22',T+'EndToEndTest.java')
# note at top
s=s.replace("Never edit files not listed under **Files**.\n","Never edit files not listed under **Files**.\nFrom T11 on, files may start as skeletons from `blocks/` (replace every TODO(loop)). Files under **Given tests:** are complete, read-only tests written in advance.\n",1)
open(p,'wb').write((b'\xef\xbb\xbf' if bom else b'')+s.replace('\n',nl).encode('utf-8')); print('ok',p)

# --- ta bort testmallar för tasks där testet nu är givet ---
raw=open(p,'rb').read(); bom=raw.startswith(b'\xef\xbb\xbf'); s=raw.decode('utf-8-sig'); nl='\r\n' if '\r\n' in s else '\n'; s=s.replace('\r\n','\n')
for tid in ['T16','T21','T22']:
    a,b=block(tid); blk=s[a:b]
    blk=re.sub(r'Start the test class EXACTLY like this.*?\n```\n[^\n]*\n','The test class is given (see **Given tests:**). Do not create or change it.\n',blk,count=1,flags=re.S)
    s=s[:a]+blk+s[b:]
open(p,'wb').write((b'\xef\xbb\xbf' if bom else b'')+s.replace('\n',nl).encode('utf-8')); print('templates removed')

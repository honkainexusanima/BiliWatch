import struct, hashlib, sys

MAGIC=b"APK Sig Block 42"

def find_eocd(d):
    p=len(d)-22
    while p>=0:
        if d[p:p+4]==b"PK\x05\x06" and p+22==len(d):
            return p
        p-=1
    raise SystemExit("no eocd")

def content_digest(d, block_start, cd_off, eocd):
    cd_size=struct.unpack_from('<I',d,eocd+12)[0]
    cd=d[cd_off:eocd]
    eocd_patched=bytearray(d[eocd:])
    struct.pack_into('<I',eocd_patched,16,block_start)
    chunks=[d[:block_start], cd, bytes(eocd_patched)]
    out=[]
    for ch in chunks:
        cnt=0
        for i in range(0,len(ch),1048576):
            piece=ch[i:i+1048576]
            out.append(hashlib.sha256(b"\xa5"+struct.pack('<I',len(piece))+piece).digest())
            cnt+=1
        # chunk count is per chunk
        out.append(b"\x5a"+struct.pack('<I',cnt))
    # NOTE: proper algorithm: digest = SHA256(0x5a || chunkCount || digestsOfAllChunks...)
    total=len(out)
    blob=bytearray(b"\x5a"+struct.pack('<I',total))
    for o in out:
        blob+=o if o[:1]==b"\x5a" else b""
    return None

def compute(d, block_start, cd_off, eocd):
    cd=d[cd_off:eocd]
    eocd_patched=bytearray(d[eocd:])
    struct.pack_into('<I',eocd_patched,16,block_start)
    digests=[]
    nchunks=0
    for ch in (d[:block_start], cd, bytes(eocd_patched)):
        cnt=0
        for i in range(0,len(ch),1048576):
            piece=ch[i:i+1048576]
            digests.append(hashlib.sha256(b"\xa5"+struct.pack('<I',len(piece))+piece).digest())
            cnt+=1
        nchunks+=1
        digests.append(None)  # placeholder not used
    digests=[x for x in digests if x]
    return hashlib.sha256(b"\x5a"+struct.pack('<I',len(digests))+b"".join(digests)).digest()

if __name__=="__main__":
    d=open(sys.argv[1],'rb').read()
    eocd=find_eocd(d)
    cd_size,cd_off=struct.unpack_from('<II',d,eocd+12)
    p=d.rfind(MAGIC,0,cd_off)
    sz=struct.unpack_from('<Q',d,p-8)[0]
    start=p+16-(sz+8)
    print('block_start',start,'cd_off',cd_off,'eocd',eocd)
    print('digest',compute(d,start,cd_off,eocd).hex())
    # parse stored digest
    body=d[start+8:p-8]
    # value of first pair = body
    val=body
    # strip leading length? value is length-prefixed list
    def lp(b,off): 
        n=struct.unpack_from('<I',b,off)[0]; return b[off+4:off+4+n]
    signers=val[4:]
    cnt=struct.unpack_from('<I',signers,0)[0]
    signer=lp(signers,4)
    sd=lp(signer,0)
    dig=lp(sd,0)
    print('algid',hex(struct.unpack_from('<I',dig,0)[0]))
    stored=lp(dig,4).hex()
    print('stored',stored)

import { initializeTestEnvironment, assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { doc, setDoc, getDoc, getDocs, collection, deleteDoc, writeBatch } from 'firebase/firestore';
import { readFileSync } from 'node:fs';
const env=await initializeTestEnvironment({projectId:'demo-sovia-r06',firestore:{rules:readFileSync(new URL('./firestore.rules',import.meta.url),'utf8')}});
try {
 await env.clearFirestore();
 const a=env.authenticatedContext('alice').firestore(), b=env.authenticatedContext('bob').firestore(), n=env.unauthenticatedContext().firestore();
 const head=(db,uid='alice')=>doc(db,'soviaCloudV2',uid,'state','backup');
 const part=(db,uid='alice',id='a'.repeat(64))=>doc(db,'soviaCloudV3',uid,'chunks',id);
 const rev=(c)=>c.repeat(32);
 const legacy={schemaVersion:2,revision:rev('a'),previous:'',payload:'{"photo":""}',deleted:false};
 const piece={schemaVersion:3,payload:'H4sIAAAA'};
 const manifest=JSON.stringify({format:'sovia-chunks-1',sections:{library:[['a'.repeat(64),8]]}});
 const v3={schemaVersion:3,revision:rev('b'),previous:rev('a'),payload:manifest,deleted:false};
 await assertFails(setDoc(head(b),legacy)); await assertFails(setDoc(head(n),legacy));
 await assertSucceeds(setDoc(head(a),legacy)); await assertSucceeds(getDoc(head(a)));
 await assertFails(getDoc(head(b))); await assertFails(getDoc(head(n)));
 await assertFails(setDoc(head(a),{...legacy,revision:rev('b'),previous:rev('f')}));
 await assertFails(setDoc(head(a),{...legacy,revision:rev('b'),previous:rev('a'),payload:'x'.repeat(720001)}));
 await assertFails(setDoc(part(b),piece)); await assertFails(setDoc(part(n),piece));
 await assertFails(setDoc(part(a,'alice','bad'),piece));
 await assertFails(setDoc(part(a),{...piece,secret:'bad'}));
 await assertFails(setDoc(part(a),{...piece,payload:'x'.repeat(270001)}));
 // Migration atomically creates pieces and advances the existing revision.
 let batch=writeBatch(a); batch.set(part(a),piece); batch.set(head(a),v3); await assertSucceeds(batch.commit());
 await assertSucceeds(getDoc(part(a))); await assertFails(getDoc(part(b))); await assertFails(getDoc(part(n)));
 await assertFails(getDocs(collection(a,'soviaCloudV3','alice','chunks')));
 await assertFails(deleteDoc(part(b))); await assertFails(deleteDoc(part(n)));
 await assertSucceeds(setDoc(part(a),piece)); await assertFails(setDoc(part(a),{...piece,payload:'changed'}));
 await assertFails(setDoc(head(a),{...v3,revision:rev('c'),previous:rev('a')}));
 await assertFails(setDoc(head(a),{...v3,revision:rev('c'),previous:rev('b'),schemaVersion:2}));
 await assertFails(setDoc(head(a),{...v3,revision:rev('c'),previous:rev('b'),payload:'x'.repeat(64001)}));
 // Stale root rejects the entire batch, including creation of a new piece.
 const second='b'.repeat(64);
 batch=writeBatch(a); batch.set(part(a,'alice',second),piece); batch.set(head(a),{...v3,revision:rev('c'),previous:rev('a')});
 await assertFails(batch.commit());
 if((await assertSucceeds(getDoc(part(a,'alice',second)))).exists()) throw new Error('Stale batch leaked a chunk');
 batch=writeBatch(a); batch.set(part(a,'alice',second),piece); batch.delete(part(a)); batch.set(head(a),{...v3,revision:rev('c'),previous:rev('b')});
 await assertSucceeds(batch.commit());
 if((await assertSucceeds(getDoc(part(a)))).exists()) throw new Error('Old piece not deleted');
 await assertFails(deleteDoc(head(a)));
 batch=writeBatch(a); batch.delete(part(a,'alice',second)); batch.set(head(a),{...v3,revision:rev('d'),previous:rev('c'),payload:'',deleted:true});
 await assertSucceeds(batch.commit());
 await assertFails(setDoc(head(a),{...v3,revision:rev('e'),previous:rev('c')}));
 await assertFails(setDoc(doc(a,'soviaCloudV1','alice','library','snapshot'),{schemaVersion:1,payload:'x'}));
 console.log('PASS: legacy migration, owner isolation, chunk validation, atomic stale-write rejection, downgrade prevention, tombstone');
} finally { await env.cleanup(); }

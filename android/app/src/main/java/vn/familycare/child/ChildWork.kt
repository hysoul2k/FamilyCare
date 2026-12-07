package vn.familycare.child

import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** Process-owned action state survives Activity recreation and prevents duplicate submits. */
object ChildWork {
 private val executor=Executors.newSingleThreadExecutor()
 private val active=AtomicBoolean(false)
 val sharingGeneration=AtomicLong(0)
 val busy get()=active.get()
 @Volatile var result="";private set
 @Volatile var version=0L;private set
 fun submit(action:()->String):Boolean {
  if(!active.compareAndSet(false,true))return false
  executor.execute{try{result=action()}finally{version++;active.set(false)}};return true
 }
}

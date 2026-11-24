/*
Copyright (C) 2009 Frédéric Zubler, Rodney J. Douglas,
Dennis Göhlsdorf, Toby Weston, Andreas Hauri, Roman Bauer,
Sabina Pfister & Adrian M. Whatley.

This file is part of CX3D.

CX3D is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

CX3D is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.

You should have received a copy of the GNU General Public License
along with CX3D.  If not, see <http://www.gnu.org/licenses/>.
*/

/**
 * Cleaned by Andreas Hauri 01.06.2010
 */
package cx3dp.parallelization.ObjectHandler.commands;

import simbiotics.core.engine.SimbioticsConfig;
import cx3dp.gui.simulation.OutD;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;

public class CommandManager {

    private static AtomicInteger barrier = new AtomicInteger();
    private static int dispatcher = 0;
    private static LinkedBlockingQueue<Command>[] complexCommandQueues = new LinkedBlockingQueue[SimbioticsConfig.complex_workers];
    //private static AtomicInteger [] complexCommandQueuesC = old AtomicInteger[ThreadHandler.complexWorkercount];
    private static LinkedBlockingQueue<Command> simpleCommandQueue = new LinkedBlockingQueue<Command>();

    static{
        reset();
    }

    private static void reset(){
        for(int i = 0; i < complexCommandQueues.length; i++){
            complexCommandQueues[i] = new LinkedBlockingQueue<Command>();
            //	complexCommandQueuesC[i] = old AtomicInteger(-1);
        }
    }


    public static void addCommandToQueue(Command newCmd){

        addCommandToQueue(newCmd, false);
    }

    public static void addCommandToQueue(Command newCmd, boolean retry){

        if(newCmd == null){
            (new Exception()).printStackTrace();
        }

        if(newCmd.commandType() == CommandType.simple){
            if(!retry)
                barrier.incrementAndGet();
            try{
                simpleCommandQueue.put(newCmd);
            }catch(InterruptedException e){
                e.printStackTrace();
            }
        }else if(newCmd.commandType() == CommandType.complex){
            if(!retry) barrier.incrementAndGet();
            dispatcher++;
            dispatcher = dispatcher % complexCommandQueues.length;
            complexCommandQueues[dispatcher].add(newCmd);
        }else{
            new RuntimeException("that command type should not exist");
        }
    }


    public static Command fetchComplexCommand(int i){
        try{
            return complexCommandQueues[i].take();
        }catch(InterruptedException e){
            e.printStackTrace();
        }
        return null;
    }


    public static Command fetchSimpleCommand(){
        try{
            return simpleCommandQueue.take();
        }catch(InterruptedException e){
            e.printStackTrace();
        }
        return null;
    }


    public static boolean allExecuted(){
        return barrier.get() == 0;
    }

    public static int getExecutionCount(){
        return barrier.get();
    }

    public static void executedOne(){
        barrier.decrementAndGet();
    }


    public static void debug_show_Contents(){
        OutD.println("CommandManager.show_Contents()");
        OutD.println("complex::::");
        //		for (Command canvas : complexCommandQueue) {
        //			if(canvas==null) continue;
        //			OutD.println("command "+canvas+" on box "+canvas.getResponseMailboxID());
        //		}
        //		OutD.println("Simple:::::");
        //		for (Command canvas : simpleCommandQueue) {
        //			if(canvas==null) continue;
        //			OutD.println("command "+canvas+" on box "+canvas.getResponseMailboxID());
        //		}
    }

}

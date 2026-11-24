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

package cx3dp.parallelization.ObjectHandler;

import simbiotics.core.engine.SimbioticsConfig;
import cx3dp.gui.simulation.OutD;
import cx3dp.parallelization.ObjectHandler.commands.CommandManager;

import java.util.ArrayList;


public class ThreadHandler {
	private static ArrayList<ComplexWorker> complex_workers = new ArrayList<ComplexWorker>();
	private static ArrayList<SimpleWorker> simple_workers = new ArrayList<SimpleWorker>();
	private static boolean tee_break = false;

	/** Initialise ThreadHandler **/
	public static void init() {
		for(int i = 0; i < SimbioticsConfig.complex_workers; i++)
			introduceNewComplexCommandWorker();
		for(int i = 0; i < SimbioticsConfig.simple_workers; i++)
			introduceNewSimpleCommandWorker();
    }

	/** Introduce worker **/
	public static ComplexWorker introduceNewComplexCommandWorker() {
		ComplexWorker worker = new ComplexWorker(complex_workers.size());
		Thread thread = new Thread(worker);
		complex_workers.add(worker);
		thread.setName("ComplexWorker: " + complex_workers.size());
		thread.start();
		thread.setPriority(2);
		return worker;
	}
	public static Worker introduceNewSimpleCommandWorker(){
		SimpleWorker worker = new SimpleWorker(simple_workers.size());
		Thread thread = new Thread(worker);
		simple_workers.add(worker);
		thread.setName("SimpleWorker: " + simple_workers.size());
		thread.start();
		thread.setPriority(2);
		return worker;
	}

	/** Worker finished **/
	public static void workerFinished(ComplexWorker w){
		complex_workers.remove(w);
	}
	public static void workerFinished(Worker w) {
		simple_workers.remove(w);
	}

	/** Utils **/
	public static void emergencyBreak(){
		OutD.println("ThreadHandler.emergencyBreak()");
		for(Worker w : simple_workers)
			w.quit();
		for(ComplexWorker w : complex_workers)
			w.quit();
		CommandManager.debug_show_Contents();
	}
	public static void waitForStopping(){
		while(tee_break){ Thread.yield(); }
		while(!CommandManager.allExecuted()){
			try{
				Thread.sleep(0);
			}catch(InterruptedException e){ e.printStackTrace(); }
		}
	}
	public static synchronized void togglePause() {
		tee_break = !tee_break;
	}
	public static void setPause(boolean val) {
		tee_break = val;
	}

}



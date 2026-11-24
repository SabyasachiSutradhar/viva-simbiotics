/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

/**
 * Cleaned by Andreas Hauri 01.06.2010
 */

package cx3dp.parallelization.ObjectHandler;

public abstract class Worker implements Runnable {
	public Worker(int worker_id) {
		this.worker_id = worker_id;
	}
	protected int worker_id;
	public abstract void quit();
	public abstract void run();
	public abstract Thread getTherad();
}
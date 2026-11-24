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

package cx3dp.parallelization.communication;

import cx3dp.gui.simulation.OutD;
import cx3dp.parallelization.ObjectHandler.ComplexWorker;
import cx3dp.utilities.HashT;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class ResponseMailbox {

	private static HashT<Long, LinkedBlockingQueue<Response>> mailboxes = new HashT<Long, LinkedBlockingQueue<Response>>(); 
	public static Response getResponse(long responseMailbox) throws TimeoutException
	{
		synchronized (mailboxes) {
			if(!mailboxes.containsKey(responseMailbox))
			{
				mailboxes.put(responseMailbox, new LinkedBlockingQueue<Response>());

			}
		}

		Response<?> r;
		ComplexWorker w = null;
		int i = 1;
		while (true) {
			try {
				r = mailboxes.get(responseMailbox).poll(1000,TimeUnit.MILLISECONDS);
				
//################################We need a proper recovery here!!
				if (r != null) {
					if(w!=null) w.quit();
					mailboxes.remove(responseMailbox);
					return r;
				}
				else
				{
					if(w==null)
					{
						//w = ThreadHandler.introduceNewComplexCommandWorker();
					}
					if(i==1)
					{
						OutD.println("\n ResponseMailbox.getResponse() got no response!!! from " + responseMailbox);
						OutD.println("\n");
					}
					if(i++%100000==0)
					{

						(new Exception()).printStackTrace();

						OutD.println("timed out:-(");
						throw new TimeoutException();
					}
				}
			} catch (InterruptedException e) {
				OutD.println("AbstractCommand.remoteExecuteAnswerException: poll interrupted");

			}
		}

	}
	
	public static Response getResponseTimedout(long responseMailbox) throws TimeoutException
	{
		synchronized (mailboxes) {
			if(!mailboxes.containsKey(responseMailbox))
			{
				mailboxes.put(responseMailbox, new LinkedBlockingQueue<Response>());

			}
		}

		Response<?> r;
		ComplexWorker w = null;
		int i = 1;
		while (true) {
			try {
				r = mailboxes.get(responseMailbox).poll(1000,TimeUnit.MILLISECONDS);
				
//################################We need a proper recovery here!!
				if (r != null) {
					if(w!=null) w.quit();
					mailboxes.remove(responseMailbox);
					return r;
				}
				else
				{
					throw new TimeoutException();
				}
			} catch (InterruptedException e) {
				OutD.println("AbstractCommand.remoteExecuteAnswerException: poll interrupted");

			}
		}

	}
	

	public static void insertIntoMailbox(long responseMailbox,Response s)
	{
		synchronized (mailboxes) {
			if(!mailboxes.containsKey(responseMailbox))
			{
				mailboxes.put(responseMailbox, new LinkedBlockingQueue<Response>());	
			}
		}
		mailboxes.get(responseMailbox).add(s);
	}

}

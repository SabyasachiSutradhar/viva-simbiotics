/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package cx3dp.spacialOrganisation;

import cx3dp.gui.simulation.OutD;
import cx3dp.gui.spacialOrganisation.WhatTheHellAreYouWaitingFor;
import cx3dp.parallelization.ObjectHandler.commands.AbstractComplexCommand;
import cx3dp.parallelization.ObjectHandler.commands.CommandManager;
import cx3dp.spacialOrganisation.commands.Remote_InsertBulk;
import cx3dp.utilities.HashT;

public class InsertionHandler {

	private static HashT<String, Remote_InsertBulk<?>> tobeInserted = new HashT<String, Remote_InsertBulk<?>>();
	
	
	public static boolean addTobeInserted(Remote_InsertBulk<?> a)
	{
		if(tobeInserted.containsKey(a.getClient())) return false;
		OutD.println("recived bulck from  "+a.getClient()+a.getStage());
		tobeInserted.put(a.getClient(), a);
		return true;
	}
	
	public static void StartArivalCheckers()
	{
		for (final SingleRemotePartitionManager i : PartitionManagerResolver.I().getRemotePartitions()) {
			CommandManager.addCommandToQueue(new AbstractComplexCommand<Integer>(){
				
				@Override
				public boolean apply() {
					
					
					String host = i.getAddress().getHost();
					String s = host+" arivalchecker";
					WhatTheHellAreYouWaitingFor.waitfor(s, "waiting for"+host+" arival checker");
					if(!tobeInserted.containsKey(host)) return true;
					tobeInserted.get(host).execute();
					tobeInserted.remove(host);
					WhatTheHellAreYouWaitingFor.notAnymore(s);
					return false;
				}
			});

		}
		
	}
}

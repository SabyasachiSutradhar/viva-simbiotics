/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package cx3dp.spacialOrganisation.commands;
import cx3dp.gui.simulation.OutD;
import cx3dp.parallelization.ObjectHandler.commands.AbstractComplexCommand;
import cx3dp.parallelization.communication.Hosts;
import cx3dp.parallelization.communication.SimpleResponse;
import cx3dp.physics.diffusion.AbstractDiffusionNode;
import cx3dp.physics.diffusion.DiffusionAddress;
import cx3dp.physics.diffusion.DiffusionMargin;
import cx3dp.physics.diffusion.DiffusionNodeManager;
import simbiotics.core.scheduler.MultiThreadScheduler;
import cx3dp.simulation.SimulationState;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import cx3dp.spacialOrganisation.PartitionManager;

import java.util.ArrayList;

public class ShipCommand extends AbstractComplexCommand<Boolean>
{
	/**
	 * 
	 */
	private static final long serialVersionUID = -7992621147396009398L;
	/**
	 * 
	 */
	ArrayList<PartitionManager> pack;
	ArrayList<AbstractDiffusionNode> difnodes; 
	ArrayList<DiffusionMargin> difnodeNeighbours; 
	ArrayList<RemoteMarginBox<?>> remotepartitions;

	public ShipCommand(ArrayList<PartitionManager> pack, ArrayList<AbstractDiffusionNode> diffNodesToShip, ArrayList<DiffusionMargin> remotediffusion, ArrayList<RemoteMarginBox<?>> remoteboxes)
	{
		this.difnodeNeighbours = remotediffusion;
		this.difnodes = diffNodesToShip;
		this.pack = pack;
		this.remotepartitions = remoteboxes;
		
	}
	@Override
	public boolean apply()
	{

		OutD.println("got the package so aplying it");
		Hosts.setActive(client);
		for(PartitionManager p : pack)
		{
			p.partition_address.setHost(Hosts.getLocalHost());
			PartitionManagerResolver.I().addPartitionManager(p);
			OutD.println("adding partitions "+p.partition_address.address);

		}
		
		DiffusionNodeManager.getInstance().clearPrefetched(getClient());
		
		ArrayList<DiffusionAddress> diffaddress = new ArrayList<DiffusionAddress>();
		
		for (AbstractDiffusionNode i : difnodes) {
			OutD.println("insert ::  "+i.toString());
			DiffusionNodeManager.getInstance().addDiffusionNode(i);
			diffaddress.add(i.getAddress());
		}
		DiffusionNodeManager.getInstance().applyAddressChanges(diffaddress);
		
		for(PartitionManager p : pack)
		{
			p.checkDiffusionHirarchie();
		}
		for (DiffusionMargin d:this.difnodeNeighbours) {
			if(!d.host.equals(Hosts.getLocalHost()))
			{
				d.applyUpdate();
			}
		}
		
		
//		DiffusionNodeManager.getInstance().debug_checkForLocalNeighbourConsistensy();
		SimulationState.getLocal().clearAverageTime();
		DiffusionNodeManager.getInstance().generateDiffusionMargin();
				
		PartitionManagerResolver.I().getHostManager(client);
		for (RemoteMarginBox<?> rpm : remotepartitions) {
			if(!rpm.thishost.equals(Hosts.getLocalHost()))
			{
				rpm.stage = SimulationState.getLocal().stage_counter;
				rpm.apply();
				rpm.setCurrent();
			}
		}
		
//		ManagedObjectBalancer.updateOtherHostsWithRemote();
		
		send(new SimpleResponse<Boolean>(mailboxID,true));
		if(!MultiThreadScheduler.active)
		{
			MultiThreadScheduler.active = true;
			//MultiThreadScheduler.logfile.printHeader();
		}
		return false;
	}
	



}
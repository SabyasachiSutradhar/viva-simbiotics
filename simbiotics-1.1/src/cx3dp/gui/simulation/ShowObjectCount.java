/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package cx3dp.gui.simulation;

import simbiotics.visualisation.ui.ExternalWindow;
import cx3dp.parallelization.ObjectHandler.ThreadHandler;
import cx3dp.parallelization.communication.Hosts;
import cx3dp.physics.diffusion.DiffusionNodeManager;
import cx3dp.simulation.SimulationState;
import cx3dp.utilities.Timer;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.core.model.World;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import cx3dp.utilities.ArrayAccessHashTable;

import java.awt.BorderLayout;
import java.awt.Graphics;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.JScrollPane;

public class ShowObjectCount extends ExternalWindow {

		public static ShowObjectCount current;

		public static int checked;

		public static int checkedIntense;

		public static int taken;

		public static int nieghbours;
	
		DefaultListModel  shown = new DefaultListModel(); 
	    public ShowObjectCount() {
	    	current = this;
	        initialize();
	        this.name = "show object count";
	    }
	    
	    double [] objectcount = new double[30];
	    int i = 0;
	    private double averagedObjectCount(double d)
	    {
	    	
	    	objectcount[i]=d;
	    	i=(i+1)%objectcount.length;
	    	double temp = 0;
	    	for (double o : objectcount) {
				temp+=o;
			}
	    	return temp/objectcount.length;
	    }
	    
	    private void initialize() {
	       
	        this.setTitle("show object count");
	        this.setSize(300, 500);
	     
	        JList list = new JList(shown);
	  
	        JScrollPane scrollPane = new JScrollPane(list);

	        JButton button = new JButton("Close");
	        button.addActionListener(new ActionListener() {
	            public void actionPerformed(ActionEvent e) {
	               ShowObjectCount.this.setVisible(true);
	               
	            }
	        });
	        JButton button2 = new JButton("Pause");
	        button2.addActionListener(new ActionListener() {
	            public void actionPerformed(ActionEvent e) {
	            	ThreadHandler.togglePause();
	            }
	        });
	        
	        
	        
	        this.setLayout(new BorderLayout(5, 5));
	        getContentPane().add(scrollPane, BorderLayout.CENTER);
	        getContentPane().add(button, BorderLayout.NORTH);
	        getContentPane().add(button2, BorderLayout.SOUTH);
	        
	    }

		@Override
		public void updateWindow() {
			shown.clear();
			try{
				World ecm = World.getInstance();
				shown.addElement("time: "+ecm.getWorldTime());
				shown.addElement("Sphere count:"+ecm.getGeometryList().size());
				shown.addElement("Spacenodes count:"+ PartitionManagerResolver.I().getTotalLocalObjectsCount());
				shown.addElement("Partitionmanager count:"+ PartitionManagerResolver.I().getLocalPartitions().size());
//				shown.addElement("Remote pm count:"+PartitionManagerResolver.getInstance().getAllRemotePartitionAddresses().size());
				shown.addElement("Diffusionnode count:"+ DiffusionNodeManager.getInstance().getDiffusionNodeCount());
				shown.addElement("nodescounter "+ World.getInstance().getPhysicalNodes());
				shown.addElement("cycle_counter: "+ SimulationState.getLocal().cycle_counter);
				shown.addElement("stage counter: "+SimulationState.getLocal().stage_counter);
				shown.addElement("recivecount: "+SimulationState.getLocal().recivecount);
				shown.addElement("sendcount: "+SimulationState.getLocal().sendcount);
				shown.addElement("total count: "+SimulationState.getLocal().totalObjectCount);
				shown.addElement("total global count: "+SimulationState.getTotalGlobalNodeCount());
				shown.addElement("1000*tottime/count"+1000* Timer.getLastTotal()/(1.0*SimulationState.getTotalGlobalNodeCount()));
				shown.addElement("av 1000*tottime/count"+averagedObjectCount(1000*Timer.getLastTotal()/(1.0*SimulationState.getTotalGlobalNodeCount())));
				shown.addElement("Av pT:"+SimulationState.getLocal().avproessingTime_in_ms);
				shown.addElement("checkedtaken:"+taken*1.0/SimulationState.getLocal().totalObjectCount);
				shown.addElement("checked:"+checked*1.0/SimulationState.getLocal().totalObjectCount);
				shown.addElement("intensecheck:"+checkedIntense*1.0/SimulationState.getLocal().totalObjectCount);
				shown.addElement("neighbours:"+nieghbours*1.0/SimulationState.getLocal().totalObjectCount);
				long nexttime = System.currentTimeMillis();
				
				
				shown.addElement("time in milies "+(nexttime-lasttime));
				shown.addElement("next: "+ Hosts.getNextHost()+" "+Hosts.isActive(Hosts.getNextHost()));
				shown.addElement("prev: "+Hosts.getPrevHost()+" "+Hosts.isActive(Hosts.getPrevHost()));
//				for (String host : Hosts.getHosts()) {
//					shown.addElement(host+" : "+ConnectionManager.getSender(host).transmissionSpeed()+" mbit/s ");
//					shown.addElement(host+" : "+ConnectionManager.getSender(host).getTransmitted()+" mbyte");
//				}
				lasttime=nexttime;
				//shown.addElement("remote hosts"+Hosts.getHosts().size());
			}
			catch (Exception e) {
				OutD.println("");
			}
		}
		private int max;
		private long lasttime=0;
		private long lasttime2=0;
		private double getAverageNeighbourcount ()
		{
			max = 0;
			double size = 0;
			ArrayAccessHashTable temp = World.getInstance().getPhysicalNodes();
			for(int i=0;i<temp.size();i++)
			{
				PhysicalNode s = temp.getIfToBeProcessed(i);
				if(s==null) continue;
				int tempi = s.getNeighboringPhysicalNodes().size();
				max = Math.max(max, tempi);
				size += tempi;
			}
			
			size/= World.getInstance().getPhysicalNodes().size();
			return size;
		}
		
		public synchronized void paint(Graphics g)
		{
			try{
				super.paint(g);
			}
			catch (Exception e) {
				// TODO: handle exception
			}
		}
	
		
		public void printout()
		{
			try{
				World ecm = World.getInstance();
				long nexttime = System.currentTimeMillis();
				OutD.println("time in milies "+(nexttime-lasttime2));
			//	ShowConsoleOutput.println("Sphere count:"+world.getPhysicalSphereList().size());
			//	ShowConsoleOutput.println("Cylinders count:"+world.getPhysicalCylinderList().size());
			//	ShowConsoleOutput.println("Spacenodes count:"+PartitionManagerResolver.getInstance().getTotalLocalObjectsCount());
			//	ShowConsoleOutput.println("Partitionmanager count:"+PartitionManagerResolver.getInstance().getAllLocalPartitionManagers().size());
//				shown.addElement("Remote pm count:"+PartitionManagerResolver.getInstance().getAllRemotePartitionAddresses().size());
			//	ShowConsoleOutput.println("Diffusionnode count:"+DiffusionNodeManager.getInstance().getDiffusionNodeCount());
			//	ShowConsoleOutput.println("Localhost name "+Hosts.getLocalHost());
			//	ShowConsoleOutput.println("cycle_counter: "+SimulationState.getLocal().cycle_counter);
			//	ShowConsoleOutput.println("stage counter: "+SimulationState.getLocal().stagecounter);
			//	ShowConsoleOutput.println("recivecount: "+SimulationState.getLocal().recivecount);
			//	ShowConsoleOutput.println("sendcount: "+SimulationState.getLocal().sendcount);
			//	ShowConsoleOutput.println("total count: "+SimulationState.getLocal().totalObjectCount);
				OutD.println("total global count: "+SimulationState.getTotalGlobalNodeCount());
				OutD.println("1000*tottime/count"+1000*Timer.getLastTotal()/(1.0*SimulationState.getTotalGlobalNodeCount()));
				OutD.println("av 1000*tottime/count"+averagedObjectCount(1000*Timer.getLastTotal()/(1.0*SimulationState.getTotalGlobalNodeCount())));
				OutD.println("Average processing Time:"+SimulationState.getLocal().avproessingTime_in_ms);
				
//				ShowConsoleOutput.println("time in milies "+(nexttime-lasttime));
//				ShowConsoleOutput.println("HOSTS:");
//				for (String host : Hosts.getHosts()) {
//					shown.addElement(host);
//				}
//				ShowConsoleOutput.println("HOSTS_N:");
//				for (String host : Hosts.getInactiveHosts()) {
//					shown.addElement(host);
//				}
//				for (String host : Hosts.getHosts()) {
//					shown.addElement(host+" : "+ConnectionManager.getSender(host).transmissionSpeed()+" mbit/s ");
//					shown.addElement(host+" : "+ConnectionManager.getSender(host).getTransmitted()+" mbyte");
//				}
				lasttime2=nexttime;
				//shown.addElement("remote hosts"+Hosts.getHosts().size());
			}
			catch (Exception e) {
				OutD.println("");
			}
			
		}
		
	    
}

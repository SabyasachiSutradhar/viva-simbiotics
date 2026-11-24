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

import simbiotics.core.engine.SimbioticsConfig;
import cx3dp.gui.simulation.OutD;
import cx3dp.parallelization.ObjectHandler.Executable;
import cx3dp.parallelization.ObjectHandler.commands.Command;
import cx3dp.parallelization.ObjectHandler.commands.CommandManager;
import cx3dp.parallelization.ObjectHandler.Serializer;
import cx3dp.simulation.SimulationState;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.SocketException;

public class Receiver implements Executable {
	
	protected ObjectInputStream is = null;
	protected Socket clientSocket = null;
	protected OutputStream os = null;
	protected Serializer s = new Serializer();
    protected String host;
    protected long lastrecivedmailbox;
    private double lastinc ;
    
    public Receiver(Socket clientSocket){
    	this.clientSocket=clientSocket;
    	try {
			this.clientSocket.setReceiveBufferSize(SimbioticsConfig.buffer_size);
			OutD.println("buffersize : " + this.clientSocket.getReceiveBufferSize());
			//this.clientSocket.setPerformancePreferences(0, 1, 10);
		} catch (SocketException e1) {
			e1.printStackTrace();
		}
    	OutD.println("Receiver instantiated!!!!*************************************");
    	int port=0;
    	try{
			//	is = old ObjectInputStream(clientSocket.getInputStream());
    			os = clientSocket.getOutputStream();
				//is = old ObjectInputStream(old InflaterInputStream(old MyBufferedInputStream(clientSocket.getInputStream(),100*1024*1024),old Inflater()));
				is = new ObjectInputStream(new MyBufferedInputStream(clientSocket.getInputStream(),100*1024*1024));
				port = is.readInt();
				sendconfirm();
    	}
    	catch(IOException e){
			System.err.println("Receiver.Receiver()");
			System.err.println(e);
			ConnectionManager.remove(host);
		};
		lastinc = System.currentTimeMillis();
		OutD.println("--> port is"+port);
		this.host = clientSocket.getInetAddress().getHostAddress()+":"+port;
	    
    }

	private void sendconfirm() throws IOException {
		os.write(12);
		os.flush();
//		ShowConsoleOutput.println("sent confirm");
	}
    
    public boolean run() 
    {
    	
		try{
			if(lastinc+10*1000<System.currentTimeMillis())
			{
				if(!host.equals(Hosts.getNextHost()) && !host.equals(Hosts.getPrevHost()))
				{
					clientSocket.close();
				}
			}
			if(clientSocket.isClosed()) return false;
	    	while(clientSocket.getInputStream().available()>0)
	    	{	
//	    		ShowConsoleOutput.println("got something");
	    		try {
	    			
	    			Object object = s.deserialize(is);
	    			sendconfirm();
	    			
	    			SimulationState.getLocal().recivecount++;
//	    			ShowConsoleOutput.println("revived!   "+object.getClass()+ " nbr ="+SimulationState.getLocal().recivecount);
	    			if(object instanceof Response)
	    			{
	    				Response resp = (Response) object;
	    				if(resp.getResponseMailbox() ==-1)
	    				{
	    					throw new RuntimeException("what mailbox is this?");
	    				}
	    				else
	    				{
	    					ResponseMailbox.insertIntoMailbox(resp.getResponseMailbox(),resp);
	    				}
	    			}
	    			else if(object instanceof Command)
	    			{
	    				lastrecivedmailbox =  ((Command)object).getResponseMailboxID();
	    				Command com = (Command)object;
	    				if(com.getClient()==null)
	    				{
	    					com.setClient(host);
	    				}
	    				CommandManager.addCommandToQueue(com);
	    			}
	    			
	    			lastinc = System.currentTimeMillis();
				} catch (ClassNotFoundException e) {
					System.err.println("Receiver.run()");
					e.printStackTrace();
				}
				
				
	    	}
	    	
		}
		catch(IOException e){
			debug_wirteStream(e);
			return false;
		}
		return true;
    }
    
     
    
    private void checkConnectionClose(Object o) {

	}
    
	private void debug_wirteStream(IOException e) {
		ConnectionManager.remove(host);
		OutD.println("Receiver.run() 2");
		e.printStackTrace();
		System.err.println(e);
		try {
			OutD.println(clientSocket.getInputStream().available());
			byte [] b = new byte[clientSocket.getInputStream().available()];
			clientSocket.getInputStream().read(b);
			for (int i =0; i<b.length ; i++) {
				OutD.print(((char)b[i]) +"");
				if(i%100==0)OutD.println();
			}
		} catch (IOException e1) {
			e1.printStackTrace();
		}
	}
    

	public  String getRemoteMachineIP() {
		return host;
	}

	public String getLocalMachineIP() {
		return clientSocket.getLocalAddress().getHostAddress();
	}
	
	public void close()
	{
		try {
			is.close();
			clientSocket.close();
		} catch (IOException e) {
			e.printStackTrace();
		}
	}
    
	public long getLastRecivedMailboxID()
	{
		return lastrecivedmailbox;
	}
	
}

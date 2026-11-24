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
import cx3dp.utilities.serialisation.CustomSerializable;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class Server implements Runnable, CustomSerializable {
    private Socket clientSocket = null;
    private ServerSocket serverSocket = null;
    private int port;
    private boolean foundPort = false;

	/** Singleton pattern **/
	private static Server current = new Server();
	public static Server getServer(){
		return current ;
	}

    public void AcceptConnections() throws IOException {
		serverSocket = new ServerSocket(port);
		Object o = new Object();
		while(true){
		    try{
		    		//OutD.println("waiting for inc con! on port "+port);
		    		
		    		clientSocket = serverSocket.accept(); 
		    		//OutD.println("got one!");

		    		synchronized(o){
		    			try{
							Receiver client = new Receiver(clientSocket);
		    				ConnectionManager.addReceiver(client.host, client);
		    			}catch(Exception e){
							System.err.println(e);
						}
		    		}
		    }catch(IOException e){
				OutD.println(e);
			}
		    Thread.yield();
		}
    }
    
	public void run() {
		boolean open = false;
		int s = 2222;
		while(!open){
			try{
				this.port = s;
				AcceptConnections();
				open = true;
			}
			catch (IOException e) {
				s++;
				OutD.println("port: "+this.port+ " taken");
			}
		}
	}
	public void setPort(int port) {
		this.port = port;
	}
	public int getPort() {
		return port;
	}
	
	public boolean isBound(){
		if(serverSocket == null)
			return false;
		return serverSocket.isBound();
	}

	@Override
	public void serialize(DataOutputStream os) throws IOException{

	}

	@Override
	public void deserialize(DataInputStream is) throws IOException{

	}
}





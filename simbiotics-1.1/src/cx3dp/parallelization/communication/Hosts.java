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
import cx3dp.utilities.VecT;
import cx3dp.parallelization.ObjectHandler.commands.AbstractSimpleCommand;
import simbiotics.core.scheduler.MultiThreadScheduler;
import cx3dp.simulation.SimulationState;
import cx3dp.utilities.serialisation.CustomSerializable;

import java.io.*;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.util.ArrayList;


public class Hosts implements CustomSerializable {

	private static String prev=""; 
	private static boolean prevactive;
	private static String next="";
	private static boolean nextactive;
	private static String local_ip ="";
	public static ArrayList<AbstractSimpleCommand> additionalInitCommands= new ArrayList<AbstractSimpleCommand>();

	public static void addAdditionalInitCommand(AbstractSimpleCommand c){
		additionalInitCommands.add(c);
	}

	public static VecT<String> getHosts(){
		VecT<String> temp = new VecT<String>();
		if(!prev.equals("")) temp.add(prev);
		if(!next.equals("")) temp.add(next);
		return temp ;
	}

	public static String getNextHost(){
		if(next.equals("")) return null;
		return next;
	}

	public static String getPrevHost(){
		if(prev.equals("")) return null;
		return prev;
	}

	public static boolean getNextActive(){
		return nextactive;
	}

	public static boolean getPrevActive(){
		return prevactive;
	}


	public static boolean isActive(String host){
		if(host == null) return false;
		if(host.equals(next)) return nextactive;
		if(host.equals(prev)) return prevactive;
		return false;
	}

	public static void setActive(String host){
		if(host.equals(next)) nextactive = true;
		if(host.equals(prev)) prevactive = true;
	}

	public static String getLocalHost() {
		while(!Server.getServer().isBound())
			Thread.yield();

		if(local_ip != "")
			return local_ip + ": " + Server.getServer().getPort();

		try{
			InetAddress address = InetAddress.getLocalHost();
			local_ip = address.getHostAddress();
			return local_ip + ": " + Server.getServer().getPort();
		}catch(UnknownHostException e){
			System.out.println("Hosts.getLocalHost() : Can not resolve the IP through internet, initialised local IP to be first network interface address on the local machine.");

			try{
				NetworkInterface n = NetworkInterface.getNetworkInterfaces().nextElement();
				InetAddress address = n.getInetAddresses().nextElement();
				local_ip = address.getHostAddress();
				local_ip += ": " + Server.getServer().getPort();
			}catch(SocketException e1){
				e1.printStackTrace();
			}
		}
		return local_ip;

	}

	private static String getCannonicalName(String host) {

		try {
			InetAddress addr;
			addr = InetAddress.getByName(host);
			return addr.getHostAddress();
		} catch (UnknownHostException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
		return "";

	}


	public static void RegisterAtNextHost()
	{

		String t = getNextHost();
		while(!t.equals(""))
		{

			t =	new HostInserter<String>(getLocalHost()).remoteExecuteAnswer(t);
			if(t.equals("")) continue;
			//  String host = getCannonicalName(masterhost)+":"+masterport;
			//  t  = getHostName(t);
			setNext(t);
		}
	}

	public static void setNext(String temp) {
		String t  = getCannonicalName(getHostName(temp));
		t += ":"+getPort(temp);
		next = t;
	}

	public static void setPrev(String temp) {
		String t  = getCannonicalName(getHostName(temp));
		t += ":"+getPort(temp);
		prev = t;
	}

	public static void avtivateHost(String host)
	{

		if(!isActive(host))
		{
			setActive(host);
			new ActivateHost<Boolean>(SimulationState.getLocal(),additionalInitCommands).remoteExecute(host);
		}
	}


	public static String getHostName(String hostNport)
	{
		return hostNport.substring(0, hostNport.indexOf(":"));
	}

	public static int getPort(String hostNport)
	{
		String h = hostNport.substring(hostNport.indexOf(":")+1,hostNport.length());
		return Integer.parseInt(h);
	}


	public static boolean isOnLocalHost(String host){
		return getLocalHost().equals(host);
	}

	public static void write(ObjectOutputStream outputStream) throws IOException {
		outputStream.writeBoolean(prevactive);
		if(prevactive)
		{
			outputStream.writeUTF(prev);
		}
		else
		{
			outputStream.writeUTF("");
		}
		outputStream.writeBoolean(nextactive);
		if(nextactive)
		{
			outputStream.writeUTF(next);
		}
		else
		{
			outputStream.writeUTF("");
		}

		outputStream.writeUTF(local_ip);
		outputStream.writeObject(additionalInitCommands);

	}

	public static void read(ObjectInputStream in) throws IOException, ClassNotFoundException {
		prevactive = in.readBoolean();
		prev = in.readUTF();
		nextactive= in.readBoolean();
		next = in.readUTF();
		local_ip = in.readUTF();
		additionalInitCommands = (ArrayList<AbstractSimpleCommand>) in.readObject();
		if(prevactive)
		{
			ping(prev);
		}
		if(nextactive)
		{
			ping(next);
		}
		boolean s = MultiThreadScheduler.active;
		
		OutD.print("waited for all pings" + s);
	}

	private static void ping(String host)
	{
		boolean answer = false;
		while(!answer)
		{
			try{
				answer = (new Ping()).remoteExecuteAnswerExceptionTimedOut(host);
			}
			catch (Exception e) {
				answer = false;
			}
		}
	}
	
	public static void executeAdditionalCommands()
	{
		for (int i=0;i<additionalInitCommands.size();i++) {
			AbstractSimpleCommand s = additionalInitCommands.get(i);
			s.apply();
		}
	}


	////////////////////////////////////////////////////////////////////////
	////////////////	    Serialization         		////////////////////
	////////////////////////////////////////////////////////////////////////

	@Override
	public void serialize(DataOutputStream os) throws IOException{

	}

	@Override
	public void deserialize(DataInputStream is) throws IOException{

	}
}


class Ping extends AbstractSimpleCommand<Boolean>
{

	@Override
	public boolean apply() {
		
		send(new SimpleResponse<Boolean>(mailboxID,true));
		
		return false;
	}
}

class HostInserter<T> extends AbstractSimpleCommand<String>
{

	public boolean apply() {
		OutD.println("register host");
		String prev = Hosts.getPrevHost();
		if(prev!=null)
		{
			SimpleResponse<String> s =new SimpleResponse<String>(mailboxID,prev);
			send(s);
			return false;
		}
		Hosts.setPrev(hostNport);
		send( new SimpleResponse<String>(mailboxID,""));
		return false;
	}

	String hostNport;

	public  HostInserter(String hostNport)
	{
		this.hostNport = hostNport;
	}

}

class ActivateHost<Boolean> extends AbstractSimpleCommand<Boolean>
{
	private ISimulationState s;
	private ArrayList<AbstractSimpleCommand> additionalInitC = new ArrayList<AbstractSimpleCommand>();
	public ActivateHost(ISimulationState s,ArrayList<AbstractSimpleCommand> additionalInitC)
	{
		this.additionalInitC = additionalInitC;
		this.s = s;
	}

	public boolean apply() {

		for (AbstractSimpleCommand s : additionalInitC) {
			s.apply();
			Hosts.addAdditionalInitCommand(s);
		}
		s.apply();
		SimulationStateManager.simulationStates.put(client, s);
		return false;
	}

}

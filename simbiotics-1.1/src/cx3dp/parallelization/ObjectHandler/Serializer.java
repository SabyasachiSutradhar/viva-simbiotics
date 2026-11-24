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

import cx3dp.gui.simulation.OutD;
import cx3dp.utilities.TimeToken;
import cx3dp.utilities.Timer;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;


public class Serializer {
	static int counter = 0;
	public void serialize(Serializable c,ObjectOutputStream oos)
	{
		try {
			TimeToken Serialisation = Timer.start("Serialisation*");
			oos.writeObject(c);
			Timer.stop(Serialisation);
		}
		catch (Exception e) {
			e.printStackTrace(); 
			
		}	
		
	}

	public Object deserialize(ObjectInputStream ois) throws IOException, ClassNotFoundException
	{
		TimeToken timerT = Timer.start("deserialize*");
		Object o = ois.readObject();
		Timer.stop(timerT);
		return o;
	}


	public static <T extends Serializable> T cloneSerializable(T a)
	{

		try {
			ObjectOutputStream oos=null;
			ByteArrayOutputStream buy=null; 

			oos = new ObjectOutputStream(buy=new ByteArrayOutputStream(5000));
			(new Serializer()).serialize(a, oos );
			ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(buy.toByteArray()));
			a = (T)(new Serializer()).deserialize(ois);
			return a;
		} 
		catch (Exception e)
		{
			OutD.println("serialisation problem " + e);
		}
		return null;
	}

	private byte [] getBytes(Serializable c)
	{
		try {
			ObjectOutputStream oos=null;
			ByteArrayOutputStream buy=null; 

			oos = new ObjectOutputStream(buy=new ByteArrayOutputStream(5000));
			oos.writeObject(c);
			return  buy.toByteArray();
		} 
		catch (Exception e)
		{
			OutD.println("serialisation problem "+e);
		}
		return null;

	}

	public int getSize(Serializable c) {
		try {
			ObjectOutputStream oos=null;
			ByteArrayOutputStream buy=null; 

			oos = new ObjectOutputStream(buy=new ByteArrayOutputStream());
			(new Serializer()).serialize(c, oos );
			return buy.toByteArray().length;
		} 
		catch (Exception e)
		{
			OutD.println("serialisation problem "+e);
		}
		return 0;
	}
}
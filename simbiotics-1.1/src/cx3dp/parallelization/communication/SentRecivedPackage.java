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

import cx3dp.utilities.HashT;

import java.io.Serializable;

public class SentRecivedPackage implements Serializable
{
	private String origin;
	private HashT<String, Long> recived;
	private HashT<String, Long> sent;
	public SentRecivedPackage( HashT<String, Long> recived,  HashT<String, Long> sent, String origin)
	{
		this.recived = recived;
		this.sent = sent;
		this.origin = origin;
	}
	
	public boolean CheckConsitency(SentRecivedPackage otherServer)
	{
		 boolean temp = recived.get(otherServer.origin) ==  otherServer.sent.get(origin);
		 temp &= recived.get(otherServer.origin) ==  otherServer.sent.get(origin);
		 return temp;
	}
	 
}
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


public class SimpleResponse<T> implements Response<T>{
	private static final long serialVersionUID = -3580862521775342955L;

	long mailbox;
	
	T response;

	private boolean close;

	public SimpleResponse(long mailbox, T response) {
		this.mailbox = mailbox;
		this.response = response;
	}
	
	public SimpleResponse() {
		this.mailbox = -1;
		this.response = null;
	}
	
	
	public String toString() {
		return response+"";
	}
	
	public T getResponse() throws Exception {
		if(response instanceof Exception)
		{
			throw (Exception)response;
		}
		return response;
	}

	public long getResponseMailbox() {
		return mailbox;
	}

	public void setResponse(T response) {
		this.response = response;		
	}

	public void setResponseMailbox(long s) {
		mailbox = s;
		
	}
	
}

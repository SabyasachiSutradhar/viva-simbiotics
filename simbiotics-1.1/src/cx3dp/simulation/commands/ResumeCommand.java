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
package cx3dp.simulation.commands;

import cx3dp.gui.simulation.OutD;
import cx3dp.parallelization.ObjectHandler.commands.AbstractSimpleCommand;
import cx3dp.parallelization.communication.SimpleResponse;

public class ResumeCommand extends AbstractSimpleCommand<Boolean>{

	@Override
	public boolean apply() {
	//	SpaceNodeFacade.pauselock.writeLock().unlock();
		OutD.println("ResumeCommand.apply()");
		send(new SimpleResponse<Boolean>(this.mailboxID,true));
		return false;
	}

}

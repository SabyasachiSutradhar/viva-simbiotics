/* Copyright (C) 2016-2017  Jonathan Naylor
School of Computing Science, Newcastle University

This file is part of the Simbiotics simulation platform.

This program is free software: you can redistribute it and/or modify it
under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful, but
WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
more details: http://www.gnu.org/licenses/gpl.html */

package simbiotics.plugs.interfaces;

import simbiotics.plugs.interfaces.iAgent;
import simbiotics.utils.json.JSONObject;

public interface iTrigger {
	void execute();
	void execute(iAgent c);
	void action();
	void setCell(iAgent c);
	iAgent getCell();

	void parseJSONParameters(JSONObject trigger_data);
}

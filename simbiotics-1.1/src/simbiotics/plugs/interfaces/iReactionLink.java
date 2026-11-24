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

import simbiotics.library.agents.Cell;

public interface iReactionLink extends iLink {
        void update();
        void install(Cell cell);
        void setState(String state);
        void setReaction(String reaction);
        void setState(iState state);
        void setReaction(iReaction reaction);
        iState getState();
        iReaction getReaction();
        iReactionLink getCopy();
}
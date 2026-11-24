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

package cx3dp.gui.simulation;

public class Hsvtorgb {

	/**
	 * Coloring RGB to HSV
	 */
	public static float[] HSV2RGB(float hue, float saturation, float value) {
        int h = (int) Math.floor(hue / 60.0f);
        float f = (hue/60.0f - h);
        float p = value*(1-saturation);
        float q = value*(1-saturation*f);
        float t = value*(1-saturation*(1-f));
        
        float[] tmp = new float[3];
        switch (h) {
            case 0: tmp[0]=value; tmp[1]=t; tmp[2]=p; break;
            case 1: tmp[0]=q; tmp[1]=value; tmp[2]=p; break;
            case 2: tmp[0]=p; tmp[1]=value; tmp[2]=t; break;
            case 3: tmp[0]=p; tmp[1]=q; tmp[2]=value; break;
            case 4: tmp[0]=t; tmp[1]=p; tmp[2]=value; break;
            case 5: tmp[0]=value; tmp[1]=p; tmp[2]=q; break;
            case 6: tmp[0]=value; tmp[1]=t; tmp[2]=p; break;
        }

    return tmp;
    }

	}



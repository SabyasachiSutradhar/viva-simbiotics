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

package cx3dp.utilities.reportgeneration;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.io.PrintStream;
import java.util.HashMap;

public class DocumentPart {

	private String templatefile;
	private HashMap<String, String> replacings = new HashMap<String, String>();
	
	public DocumentPart(String templatefile)
	{
		this.templatefile = templatefile;
	}
	
	public void putReplacings(String replaceable,String replacing)
	{
		replacings.put(replaceable, replacing);
	}
	
	public void report(PrintStream out) {

	    
	    File file = new File(templatefile);
        StringBuffer contents = new StringBuffer();
        BufferedReader reader = null;
 
        try
        {
            reader = new BufferedReader(new FileReader(file));
            String text = null;
 
            // repeat until all lines is read
            while ((text = reader.readLine()) != null)
            {
                contents.append(text).append(System.getProperty("line.separator"));
            }
            text =contents.toString(); 
            for (String rep : replacings.keySet()) {
            	text = text.replace(rep,replacings.get(rep));
	    	}
            out.println(text);
        } catch (FileNotFoundException e)
        {
            e.printStackTrace();
        } catch (IOException e)
        {
            e.printStackTrace();
        } finally
        {
            try
            {
                if (reader != null)
                {
                    reader.close();
                }
            } catch (IOException e)
            {
                e.printStackTrace();
            }
        }
		
	}

	public void setTemplatefile(String templatefile) {
		this.templatefile = templatefile;
	}

	public String getTemplatefile() {
		return templatefile;
	}

}

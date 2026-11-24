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

import java.io.File;
import java.io.FileNotFoundException;
import java.io.PrintStream;
import java.util.ArrayList;

public class Report {

	private String reportfile;
	private DocumentPart header;
	private DocumentPart footer;
	private ArrayList<DocumentPart> mainparts = new ArrayList<DocumentPart>();
	
	public Report(String reportfile)
	{
		this.reportfile = reportfile;
	}
	
	
	public void addMainPart(DocumentPart mainpart)
	{
		mainparts.add(mainpart);
	}

	public void setHeader(DocumentPart header) {
		this.header = header;
	}

	public DocumentPart getHeader() {
		return header;
	}

	public void setFooter(DocumentPart footer) {
		this.footer = footer;
	}

	public DocumentPart getFooter() {
		return footer;
	}
	
	public void GenerateCurrentReprt()
	{
		File mfile = new File(reportfile);
		try{
			mfile.delete();
		}
		catch (Exception e) {
			
		}
		PrintStream out=System.out;
		try {
		 	out = new PrintStream(mfile);
		 	
		} catch (FileNotFoundException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
		header.report(out);
		for (DocumentPart p : mainparts) {
			p.report(out);
		}
		footer.report(out);
		out.close();
	}
	
}

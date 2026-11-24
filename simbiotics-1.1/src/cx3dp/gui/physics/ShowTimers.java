/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package cx3dp.gui.physics;

import simbiotics.visualisation.ui.ExternalWindow;
import simbiotics.core.model.World;
import cx3dp.utilities.Timer;

import java.awt.BorderLayout;
import java.awt.Graphics;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.JScrollPane;

public class ShowTimers extends ExternalWindow {

	DefaultListModel  shown = new DefaultListModel(); 
	public ShowTimers() {
		initialize();
		this.name = "Show timers";
	}


	private void initialize() {

		this.setTitle(name);
		this.setSize(300, 500);

		JList list = new JList(shown);

		JScrollPane scrollPane = new JScrollPane(list);

		JButton button = new JButton("Close");
		button.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				ShowTimers.this.setVisible(true);
			}
		});
		this.setLayout(new BorderLayout(5, 5));
		getContentPane().add(scrollPane, BorderLayout.CENTER);
		getContentPane().add(button, BorderLayout.SOUTH);
	}

	@Override
	public  void updateWindow() {
		shown.clear();
		shown.addElement(String.format("World Time: %4.2f%n", World.getInstance().getWorldTime()));
		shown.addElement("one round time in milis: "+ Timer.getLastTotal());
		shown.addElement("----");

		for(String t: Timer.getTimerStringInfo()){
			shown.addElement(t);
		}
	}

	public void paint(Graphics g)
	{
		try{
			super.paint(g);
		}
		catch (ArrayIndexOutOfBoundsException e) {
			// TODO: handle exception
		}
		catch (Exception e) {

		}
	}





}

import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class CPUSchedulingCalculator extends JFrame {
    Color bg = new Color(250,247,254), light = new Color(239,225,253),
          purple = new Color(153,105,207), dark = new Color(75,31,120),
          border = new Color(210,187,238), pink = new Color(255,211,229);

    DefaultTableModel input, output;
    JTable table;
    JComboBox<String> algorithm, mode;
    JLabel avgTAT, avgWT, avgRT;
    Chart chart = new Chart();
    File file = new File("cpu_history.dat");

    ArrayList<Process> lastInput = new ArrayList<>();
    Result lastResult;
    String lastAlgorithm, lastMode;

    static class Process implements Serializable {
        String id;
        int at, bt, priority;
        Process(String id,int at,int bt,int p) {
            this.id=id; this.at=at; this.bt=bt; priority=p;
        }
    }

    static class Job {
        String id;
        int at,bt,priority,remaining,first=-1,ct,tat,wt,rt,order;
        Job(Process p,int i) {
            id=p.id; at=p.at; bt=p.bt; priority=p.priority;
            remaining=bt; order=i;
        }
    }

    static class Segment {
        String id;
        int start,end;
        Segment(String id,int s,int e) {
            this.id=id; start=s; end=e;
        }
    }

    static class Result {
        ArrayList<Job> jobs;
        ArrayList<Segment> timeline;
        double tat,wt,rt;
        Result(ArrayList<Job> j,ArrayList<Segment> t) {
            jobs=j; timeline=t;
            for(Job p:j) {
                tat+=p.tat; wt+=p.wt; rt+=p.rt;
            }
            tat/=j.size(); wt/=j.size(); rt/=j.size();
        }
    }

    static class Saved implements Serializable {
        String date,algorithm,mode;
        ArrayList<Process> processes;
        Saved(String a,String m,ArrayList<Process> p) {
            date=LocalDateTime.now().format(
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            algorithm=a; mode=m; processes=new ArrayList<>(p);
        }
    }

    public CPUSchedulingCalculator() {
        setTitle("CPU Scheduling Calculator");
        setSize(1350,900);
        setMinimumSize(new Dimension(1000,700));
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        add(header(),BorderLayout.NORTH);
        add(mainPanel(),BorderLayout.CENTER);
        setVisible(true);
    }

    JLabel label(String text,int size) {
        JLabel l=new JLabel(text);
        l.setFont(new Font("Segoe UI",Font.BOLD,size));
        l.setForeground(dark);
        return l;
    }

    JButton button(String text,Color color) {
        JButton b=new JButton(text);
        b.setFont(new Font("Segoe UI",Font.BOLD,12));
        b.setBackground(color);
        b.setForeground(dark);
        b.setOpaque(true);
        b.setFocusPainted(false);
        b.setCursor(new Cursor(Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(border),
            BorderFactory.createEmptyBorder(9,13,9,13)));
        return b;
    }

    JPanel header() {
        JPanel p=new JPanel(new GridLayout(2,1,0,5));
        p.setBackground(light);
        p.setBorder(BorderFactory.createEmptyBorder(16,22,16,22));
        JLabel title=label("CPU Scheduling Calculator",30);
        JLabel sub=new JLabel("Enter processes, select an algorithm, and calculate results.");
        sub.setForeground(new Color(126,105,151));
        p.add(title); p.add(sub);
        return p;
    }

    JPanel section(String title) {
        JPanel p=new JPanel(new BorderLayout(8,10));
        p.setBackground(new Color(248,243,253));
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(border),
            BorderFactory.createEmptyBorder(12,14,12,14)));
        p.add(label(title,17),BorderLayout.NORTH);
        return p;
    }

    JPanel mainPanel() {
        JPanel p=new JPanel();
        p.setBackground(bg);
        p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createEmptyBorder(14,16,14,16));
        p.add(processSection());
        p.add(Box.createVerticalStrut(12));
        p.add(optionSection());
        p.add(Box.createVerticalStrut(12));
        p.add(ganttSection());
        p.add(Box.createVerticalStrut(12));
        p.add(resultSection());

        JScrollPane scroll=new JScrollPane(p);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(15);
        JPanel wrapper=new JPanel(new BorderLayout());
        wrapper.add(scroll);
        return wrapper;
    }

    void styleTable(JTable t) {
        t.setFont(new Font("Segoe UI",Font.PLAIN,13));
        t.setForeground(dark);
        t.setBackground(Color.WHITE);
        t.setRowHeight(34);
        t.setGridColor(border);
        t.setSelectionBackground(new Color(233,217,250));
        t.getTableHeader().setBackground(new Color(235,222,249));
        t.getTableHeader().setForeground(dark);
        t.getTableHeader().setFont(new Font("Segoe UI",Font.BOLD,13));
        t.getTableHeader().setReorderingAllowed(false);
    }

    JPanel processSection() {
        JPanel p=section("1. Process Input");
        input=new DefaultTableModel(
            new String[]{"Process ID","Arrival Time","Burst Time","Priority"},0);
        table=new JTable(input);
        styleTable(table);

        input.addTableModelListener(e->clearResults());

        JPanel buttons=new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.setOpaque(false);
        JButton add=button("+ Add Process",purple);
        JButton remove=button("Remove Selected",pink);
        JButton clear=button("Clear All",light);
        buttons.add(add); buttons.add(remove); buttons.add(clear);
        add.addActionListener(e->addProcess());
        remove.addActionListener(e->{
            int r=table.getSelectedRow();
            if(r>=0) input.removeRow(r);
            else message("Select a process first.");
        });
        clear.addActionListener(e->{
            if(input.getRowCount()>0 && confirm("Clear all processes?"))
                input.setRowCount(0);
        });

        JPanel center=new JPanel(new BorderLayout(0,8));
        center.setOpaque(false);
        center.add(new JScrollPane(table));
        center.add(buttons,BorderLayout.SOUTH);
        p.add(center);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE,240));
        return p;
    }

    void addProcess() {
        JTextField id=new JTextField(),at=new JTextField("0"),
                   bt=new JTextField("1"),pr=new JTextField("1");
        JPanel form=new JPanel(new GridLayout(4,2,8,8));
        form.add(new JLabel("Process ID:")); form.add(id);
        form.add(new JLabel("Arrival Time:")); form.add(at);
        form.add(new JLabel("Burst Time:")); form.add(bt);
        form.add(new JLabel("Priority:")); form.add(pr);

        if(JOptionPane.showConfirmDialog(this,form,"Add Process",
            JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION) return;

        try {
            String name=id.getText().trim();
            int a=Integer.parseInt(at.getText());
            int b=Integer.parseInt(bt.getText());
            int priority=Integer.parseInt(pr.getText());

            if(name.isEmpty() || a<0 || b<=0 || priority<0 ||
               name.contains(",") || name.contains(";"))
                throw new Exception();

            for(int i=0;i<input.getRowCount();i++)
                if(input.getValueAt(i,0).toString().equalsIgnoreCase(name))
                    throw new Exception();

            input.addRow(new Object[]{name,a,b,priority});
        } catch(Exception ex) {
            message("Invalid input or duplicate Process ID.");
        }
    }

    JPanel optionSection() {
        JPanel p=section("2. Scheduling Options");
        algorithm=new JComboBox<>(new String[]{
            "FCFS","SJF (Non-preemptive)","SRTF (Preemptive)","Priority"
        });
        mode=new JComboBox<>(new String[]{"Non-preemptive","Preemptive"});
        mode.setEnabled(false);

        algorithm.addActionListener(e->
            mode.setEnabled(algorithm.getSelectedItem().equals("Priority")));

        JPanel controls=new JPanel(new FlowLayout(FlowLayout.LEFT,10,8));
        controls.setOpaque(false);
        controls.add(label("Algorithm:",13));
        controls.add(algorithm);
        controls.add(label("Priority Mode:",13));
        controls.add(mode);

        JButton run=button("Calculate",purple);
        JButton save=button("Save",light);
        JButton history=button("View History",light);
        JButton delete=button("Delete Saved",pink);

        run.addActionListener(e->runScheduling());
        save.addActionListener(e->saveSimulation());
        history.addActionListener(e->showHistory());
        delete.addActionListener(e->deleteSaved());

        controls.add(run); controls.add(save);
        controls.add(history); controls.add(delete);
        p.add(controls);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE,120));
        return p;
    }

    JPanel ganttSection() {
        JPanel p=section("3. Gantt Chart");
        JScrollPane scroll=new JScrollPane(chart);
        scroll.setPreferredSize(new Dimension(1000,125));
        scroll.setBorder(BorderFactory.createLineBorder(border));
        p.add(scroll);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE,200));
        return p;
    }

    class Chart extends JPanel {
        ArrayList<Segment> segments=new ArrayList<>();
        Color[] colors={new Color(178,139,226),new Color(139,176,239),
            new Color(239,133,190),new Color(133,192,173),
            new Color(235,177,135),new Color(191,157,225)};

        Chart() {
            setBackground(Color.WHITE);
            setPreferredSize(new Dimension(1000,125));
        }

        void update(ArrayList<Segment> data) {
            segments=new ArrayList<>(data);
            int end=0;
            for(Segment s:data) end=Math.max(end,s.end);
            setPreferredSize(new Dimension(Math.max(1000,end*65+60),125));
            revalidate(); repaint();
        }

        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2=(Graphics2D)g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

            if(segments.isEmpty()) {
                g2.setColor(dark);
                g2.drawString("Gantt chart will appear here.",20,55);
                g2.dispose(); return;
            }

            int x=20,y=17,h=42,scale=65;
            for(Segment s:segments) {
                int w=(s.end-s.start)*scale;
                g2.setColor(s.id.equals("IDLE")?Color.GRAY:
                    colors[Math.floorMod(s.id.hashCode(),colors.length)]);
                g2.fillRoundRect(x,y,w,h,7,7);
                g2.setColor(Color.WHITE);
                g2.drawString(s.id,x+w/2-g2.getFontMetrics().stringWidth(s.id)/2,y+26);
                g2.setColor(dark);
                g2.drawLine(x,y+h,x,y+h+8);
                g2.drawString(""+s.start,x-3,y+h+27);
                x+=w;
            }
            Segment last=segments.get(segments.size()-1);
            g2.setColor(dark);
            g2.drawLine(x,y+h,x,y+h+8);
            g2.drawString(""+last.end,x-4,y+h+27);
            g2.dispose();
        }
    }

    JPanel resultSection() {
        JPanel p=section("4. Scheduling Results");
        output=new DefaultTableModel(new String[]{
            "Process ID","AT","BT","Priority","CT","TAT","WT","RT"},0);
        JTable t=new JTable(output);
        styleTable(t);
        t.setDefaultEditor(Object.class,null);

        avgTAT=label("Average TAT: —",14);
        avgWT=label("Average WT: —",14);
        avgRT=label("Average RT: —",14);

        JPanel averages=new JPanel(new FlowLayout(FlowLayout.CENTER,20,8));
        averages.setBackground(new Color(230,211,250));
        averages.add(avgTAT); averages.add(avgWT); averages.add(avgRT);

        JPanel center=new JPanel(new BorderLayout(0,8));
        center.setOpaque(false);
        center.add(new JScrollPane(t));
        center.add(averages,BorderLayout.SOUTH);
        p.add(center);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE,260));
        return p;
    }

    ArrayList<Process> readProcesses() {
        ArrayList<Process> list=new ArrayList<>();
        HashSet<String> ids=new HashSet<>();
        if(table.isEditing()) table.getCellEditor().stopCellEditing();

        for(int i=0;i<input.getRowCount();i++) {
            try {
                String id=input.getValueAt(i,0).toString().trim();
                int at=Integer.parseInt(input.getValueAt(i,1).toString());
                int bt=Integer.parseInt(input.getValueAt(i,2).toString());
                int pr=Integer.parseInt(input.getValueAt(i,3).toString());

                if(id.isEmpty() || at<0 || bt<=0 || pr<0 ||
                   !ids.add(id.toLowerCase()))
                    throw new Exception();

                list.add(new Process(id,at,bt,pr));
            } catch(Exception ex) {
                throw new IllegalArgumentException("Check process row "+(i+1)+".");
            }
        }
        if(list.isEmpty()) throw new IllegalArgumentException("Add at least one process.");
        return list;
    }

    boolean better(Job a,Job b,String algo) {
        if(algo.equals("SJF") && a.bt!=b.bt) return a.bt<b.bt;
        if(algo.equals("SRTF") && a.remaining!=b.remaining)
            return a.remaining<b.remaining;
        if(algo.equals("Priority") && a.priority!=b.priority)
            return a.priority<b.priority;
        if(a.at!=b.at) return a.at<b.at;
        return a.order<b.order;
    }

    void addSegment(ArrayList<Segment> list,String id,int start,int end) {
        if(!list.isEmpty()) {
            Segment s=list.get(list.size()-1);
            if(s.id.equals(id) && s.end==start) {
                s.end=end; return;
            }
        }
        list.add(new Segment(id,start,end));
    }

    Result calculate(ArrayList<Process> processes,String algo,String selectedMode) {
        ArrayList<Job> jobs=new ArrayList<>();
        ArrayList<Segment> timeline=new ArrayList<>();

        for(int i=0;i<processes.size();i++)
            jobs.add(new Job(processes.get(i),i));

        boolean preemptive=algo.equals("SRTF") ||
            (algo.equals("Priority") && selectedMode.equals("Preemptive"));

        int time=0,completed=0;
        Job current=null;

        while(completed<jobs.size()) {
            Job selected=null;

            if(!preemptive && current!=null && current.remaining>0) {
                selected=current;
            } else {
                for(Job j:jobs)
                    if(j.remaining>0 && j.at<=time &&
                       (selected==null || better(j,selected,algo)))
                        selected=j;
            }

            if(selected==null) {
                addSegment(timeline,"IDLE",time,time+1);
                time++; current=null; continue;
            }

            if(selected.first==-1) selected.first=time;
            selected.remaining--;
            addSegment(timeline,selected.id,time,time+1);
            time++;

            if(selected.remaining==0) {
                selected.ct=time;
                selected.tat=selected.ct-selected.at;
                selected.wt=selected.tat-selected.bt;
                selected.rt=selected.first-selected.at;
                completed++; current=null;
            } else current=selected;
        }
        return new Result(jobs,timeline);
    }

    String getAlgorithm() {
        String a=algorithm.getSelectedItem().toString();
        if(a.startsWith("SJF")) return "SJF";
        if(a.startsWith("SRTF")) return "SRTF";
        return a;
    }

    void runScheduling() {
        try {
            lastInput=readProcesses();
            lastAlgorithm=getAlgorithm();
            lastMode=mode.getSelectedItem().toString();
            lastResult=calculate(lastInput,lastAlgorithm,lastMode);
            displayResults(lastResult);
        } catch(Exception ex) {
            message(ex.getMessage());
        }
    }

    void displayResults(Result r) {
        output.setRowCount(0);
        for(Job j:r.jobs)
            output.addRow(new Object[]{j.id,j.at,j.bt,j.priority,
                j.ct,j.tat,j.wt,j.rt});

        avgTAT.setText(String.format("Average TAT: %.2f",r.tat));
        avgWT.setText(String.format("Average WT: %.2f",r.wt));
        avgRT.setText(String.format("Average RT: %.2f",r.rt));
        chart.update(r.timeline);
    }

    void clearResults() {
        lastResult=null;
        lastInput.clear();
        output.setRowCount(0);
        avgTAT.setText("Average TAT: —");
        avgWT.setText("Average WT: —");
        avgRT.setText("Average RT: —");
        chart.update(new ArrayList<>());
    }

    @SuppressWarnings("unchecked")
    ArrayList<Saved> readHistory() {
        if(!file.exists()) return new ArrayList<>();
        try(ObjectInputStream in=new ObjectInputStream(new FileInputStream(file))) {
            return (ArrayList<Saved>)in.readObject();
        } catch(Exception ex) {
            message("Unable to read saved history.");
            return new ArrayList<>();
        }
    }

    void writeHistory(ArrayList<Saved> data) {
        try(ObjectOutputStream out=new ObjectOutputStream(new FileOutputStream(file))) {
            out.writeObject(data);
        } catch(IOException ex) {
            message("Unable to save history.");
        }
    }

    void saveSimulation() {
        if(lastResult==null) {
            message("Calculate first before saving."); return;
        }
        try {
            if(!sameProcesses(readProcesses(),lastInput) ||
               !getAlgorithm().equals(lastAlgorithm) ||
               !mode.getSelectedItem().toString().equals(lastMode)) {
                message("Settings or processes changed. Calculate again before saving.");
                return;
            }
            ArrayList<Saved> history=readHistory();
            history.add(new Saved(lastAlgorithm,lastMode,lastInput));
            writeHistory(history);
            message("Simulation saved successfully!");
        } catch(Exception ex) {
            message(ex.getMessage());
        }
    }

    boolean sameProcesses(ArrayList<Process> a,ArrayList<Process> b) {
        if(a.size()!=b.size()) return false;
        for(int i=0;i<a.size();i++) {
            Process x=a.get(i),y=b.get(i);
            if(!x.id.equals(y.id)||x.at!=y.at||x.bt!=y.bt||
               x.priority!=y.priority) return false;
        }
        return true;
    }

    void showHistory() {
        ArrayList<Saved> history=readHistory();
        if(history.isEmpty()) {
            message("No saved simulations yet."); return;
        }

        DefaultTableModel model=new DefaultTableModel(
            new String[]{"Date Saved","Algorithm","Mode","Processes"},0);
        for(Saved s:history)
            model.addRow(new Object[]{s.date,s.algorithm,s.mode,s.processes.size()});

        JTable t=new JTable(model);
        styleTable(t);
        t.setDefaultEditor(Object.class,null);

        JButton load=button("Load Selected",purple);
        JButton delete=button("Delete Selected",pink);
        JPanel buttons=new JPanel();
        buttons.add(load); buttons.add(delete);

        JDialog d=new JDialog(this,"Saved Simulations",true);
        d.setSize(780,400);
        d.setLocationRelativeTo(this);
        d.add(new JScrollPane(t),BorderLayout.CENTER);
        d.add(buttons,BorderLayout.SOUTH);

        load.addActionListener(e->{
            int row=t.getSelectedRow();
            if(row<0) { message("Select a simulation."); return; }

            Saved s=history.get(row);
            input.setRowCount(0);
            for(Process p:s.processes)
                input.addRow(new Object[]{p.id,p.at,p.bt,p.priority});

            algorithm.setSelectedItem(s.algorithm.equals("SJF")?
                "SJF (Non-preemptive)":s.algorithm.equals("SRTF")?
                "SRTF (Preemptive)":s.algorithm);
            mode.setEnabled(s.algorithm.equals("Priority"));
            mode.setSelectedItem(s.mode);

            lastInput=new ArrayList<>(s.processes);
            lastAlgorithm=s.algorithm;
            lastMode=s.mode;
            lastResult=calculate(lastInput,lastAlgorithm,lastMode);
            displayResults(lastResult);
            d.dispose();
        });

        delete.addActionListener(e->{
            int row=t.getSelectedRow();
            if(row<0) { message("Select a simulation."); return; }
            if(confirm("Permanently delete this saved simulation?")) {
                history.remove(row);
                writeHistory(history);
                model.removeRow(row);
                if(model.getRowCount()==0) d.dispose();
            }
        });

        d.setVisible(true);
    }

    void deleteSaved() {
        showHistory();
    }

    boolean confirm(String text) {
        return JOptionPane.showConfirmDialog(this,text,"Confirm",
            JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION;
    }

    void message(String text) {
        JOptionPane.showMessageDialog(this,text);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(CPUSchedulingCalculator::new);
    }
}


package com.tuapp.pasosapp

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter

class PagerAdapter(activity: FragmentActivity) : FragmentStateAdapter(activity) {
    override fun getItemCount(): Int = 5

    override fun createFragment(position: Int): Fragment {
        return when (position) {
            0 -> InicioFragment()
            1 -> ActividadFragment()
            2 -> EstadisticasFragment()
            3 -> RutasFragment()
            else -> PerfilFragment()
        }
    }
}

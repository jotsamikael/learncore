import { NgModule } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';
import { PermissionCodes } from '../../core/constants/permission-codes';
import { PermissionGuard } from '../../core/guards/permission.guard';
import { DashboardComponent } from './dashboard/dashboard.component';
import { TenantsComponent } from './tenants/tenants.component';
import { PlatformStaffComponent } from './platform-staff/platform-staff.component';
import { TenantStaffComponent } from './tenant-staff/tenant-staff.component';
import { StudentsComponent } from './students/students.component';
import { StudentFollowUpComponent } from './student-follow-up/student-follow-up.component';
import { ProfileComponent } from './profile/profile.component';
import { QuestionComponent } from './question/question.component';
import { ImportQuestionComponent } from './import-question/import-question.component';
import { QuestionReportComponent } from './question-report/question-report.component';
import { QuestionSortingComponent } from './question-sorting/question-sorting.component';
import { CategoryComponent } from './category/category.component';
import { LanguagesComponent } from './language/language.component';
import { LessonComponent } from './lesson/lesson.component';
import { MiniGamesComponent } from './mini-games/mini-games.component';
import { QuizzesComponent } from './quizzes/quizzes.component';
import { TenantSettingsComponent } from './tenant-settings/tenant-settings.component';
const routes: Routes = [
  {
    path: '',
    canActivateChild: [PermissionGuard],
    children: [
      {
        path: '',
        redirectTo: 'dashboard',
        pathMatch: 'full',
      },
      {
        path: 'dashboard',
        component: DashboardComponent,
        data: {
          title: 'Dashboard',
          breadcrumb: 'Dashboard',
        },
      },
      {
        path: 'languages',
        component: LanguagesComponent,
        data: {
          title: 'Languages',
          permissions: [PermissionCodes.TENANT_LANGUAGE_READ],
          scope: 'tenant',
        },
      },
      {
        path: 'categories',
        component: CategoryComponent,
        data: {
          title: 'Categories',
          permissions: [PermissionCodes.TENANT_CATEGORY_READ],
          scope: 'tenant',
        },
      },
      {
        path: 'questions',
        component: QuestionComponent,
        data: {
          title: 'Questions',
          permissions: [PermissionCodes.TENANT_QUESTION_READ],
          scope: 'tenant',
        },
      },
      {
        path: 'sort-questions',
        component: QuestionSortingComponent,
        data: {
          title: 'Sort questions by competency',
          permissions: [PermissionCodes.TENANT_QUESTION_UPDATE],
          scope: 'tenant',
        },
      },
      {
        path: 'import-questions',
        component: ImportQuestionComponent,
        data: {
          title: 'Import Questions',
          permissions: [PermissionCodes.TENANT_QUESTION_CREATE],
          scope: 'tenant',
        },
      },
      {
        path: 'lessons',
        component: LessonComponent,
        data: {
          title: 'Lessons',
          permissions: [PermissionCodes.TENANT_LESSON_READ],
          scope: 'tenant',
        },
      },
      {
        path: 'daily-quizzes',
        component: QuizzesComponent,
        data: {
          title: 'Daily quizzes',
          kind: 'daily',
          permissions: [PermissionCodes.TENANT_DAILY_QUIZ_READ],
          scope: 'tenant',
        },
      },
      {
        path: 'weekly-exams',
        component: QuizzesComponent,
        data: {
          title: 'Weekly exams',
          kind: 'weekly',
          permissions: [PermissionCodes.TENANT_WEEKLY_QUIZ_READ],
          scope: 'tenant',
        },
      },
      {
        path: 'mini-games',
        component: MiniGamesComponent,
        data: {
          title: 'Mini-games',
          permissions: [PermissionCodes.TENANT_MINI_GAME_READ],
          scope: 'tenant',
        },
      },
      {
        path: 'question-report',
        component: QuestionReportComponent,
        data: {
          title: 'Question reports',
          permissions: [PermissionCodes.TENANT_QUESTION_REPORT_READ],
          scope: 'tenant',
        },
      },
      {
        path: 'students',
        component: StudentsComponent,
        data: {
          title: 'Students',
          permissions: [PermissionCodes.TENANT_STUDENT_READ],
          scope: 'tenant',
        },
      },
      {
        path: 'student-follow-up',
        component: StudentFollowUpComponent,
        data: {
          title: 'Student follow-up',
          permissions: [PermissionCodes.TENANT_STUDENT_PROGRESS_READ],
          scope: 'tenant',
        },
      },
      {
        path: 'staff',
        component: TenantStaffComponent,
        data: {
          title: 'Staff',
          permissions: [PermissionCodes.ADMIN_STAFF_READ],
          scope: 'tenant',
        },
      },
      
      {
        path: 'roles',
        loadComponent: () =>
          import('./roles/roles.component').then((m) => m.RolesComponent),
        data: {
          title: 'Roles',
          permissions: [PermissionCodes.ADMIN_ROLE_READ, PermissionCodes.PLATFORM_ROLE_READ],
          //scope: 'tenant',
        },
      },
        {
        path: 'tenants',
        component: TenantsComponent,
        data: {
          title: 'Tenants',
          permissions: [PermissionCodes.TENANT_READ],
          scope: 'platform',
        },
      },
      {
        path: 'settings',
        component: TenantSettingsComponent,
        data: {
          title: 'Tenant Settings',
          permissions: [PermissionCodes.ADMIN_TENANT_READ],
          scope: 'tenant',
        },
      },
      {
        path: 'platform/staff',
        component: PlatformStaffComponent,
        data: {
          title: 'Platform Staff',
          permissions: [PermissionCodes.PLATFORM_STAFF_READ],
          scope: 'platform',
        },
      },
      {
        path: 'platform/roles',
        loadComponent: () =>
          import('./roles/roles.component').then((m) => m.RolesComponent),
        data: {
          title: 'Platform Roles',
          permissions: [PermissionCodes.PLATFORM_ROLE_READ],
          scope: 'platform',
        },
      },
      {
        path: 'profile',
        component: ProfileComponent,
        data: {
          title: 'Profile',
        },
      },
    ],
  },
];

@NgModule({
  imports: [RouterModule.forChild(routes)],
  exports: [RouterModule],
})
export class LearncoreRoutingModule {}

import Link from 'next/link'

export default function Users() {
  return (
    <ul>
      <li><Link href="/admin/dashboard/users/1">User 1</Link></li>
      <li><Link href="/admin/dashboard/users">Users</Link></li>
    </ul>
  )
}
